package com.cmsj.pet.kind;

import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.Pets;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.roster.PetRoster;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A pet slime (size 2 or more) doesn't go down when it would die: like a vanilla slime it splits into 2 to 4 smaller
 * slimes, which fight for its owner for {@link #SPLIT_TICKS} (10 s) and then join again into the pet. While split the
 * pet itself is hidden, follows its small slimes and can't be stored, recalled or released. Each small slime still
 * standing brings back its share of the pet's health, scaled by the health it has left (all of them unhurt: full
 * health); if they all fall first, the pet goes down like any pet.
 */
public final class SlimeSplit {
	public static final int SPLIT_TICKS = 200;

	/** Parent slime -> its small slimes. Not saved: after a restart the pet simply joins again. */
	private static final Map<UUID, List<UUID>> CHILDREN = new HashMap<>();

	private SlimeSplit() {
	}

	public static boolean isSplit(@Nullable Entity entity) {
		return entity instanceof Mob mob && mob.hasAttached(PetAttachments.SPLIT);
	}

	/** A split slime can't be hurt (only {@code /kill} and the void reach it). */
	public static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		return !isSplit(entity) || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
	}

	/** Registered before {@code PetDowned}: a slime that splits doesn't go down. */
	public static boolean allowDeath(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof AbstractCubeMob slime) || !Pets.isPet(slime) || PetMinions.isMinion(slime) || isSplit(slime)
				|| PetDowned.isDowned(slime) || slime.getSize() < 2 || source.is(DamageTypes.GENERIC_KILL)
				|| source.is(DamageTypes.FELL_OUT_OF_WORLD) || !(slime.level() instanceof ServerLevel level)) {
			return true;
		}
		split(level, slime, source.getEntity() instanceof LivingEntity attacker ? attacker : null);
		return false;
	}

	private static void split(ServerLevel level, AbstractCubeMob slime, @Nullable LivingEntity attacker) {
		PetData data = Pets.get(slime);
		if (data == null) {
			return;
		}
		int size = slime.getSize() / 2;
		int count = 2 + slime.getRandom().nextInt(3);
		LivingEntity target = attacker != null && attacker.isAlive() && !Pets.sameTeam(slime, attacker) ? attacker : null;
		List<UUID> children = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			double dx = (i % 2 - 0.5) * slime.getBbWidth() / 2.0;
			double dz = (i / 2 - 0.5) * slime.getBbWidth() / 2.0;
			// A little longer than the split, in case the pet is unloaded and can't call them back.
			Mob minion = PetMinions.spawn(level, EntityTypes.SLIME, data.owner(), slime.position().add(dx, 0.5, dz), SPLIT_TICKS + 40, target);
			if (minion instanceof AbstractCubeMob small) {
				small.setSize(size, true);
				PetLevels.refresh(small);
				small.setHealth(small.getMaxHealth());
				children.add(small.getUUID());
			}
		}
		CHILDREN.put(slime.getUUID(), children);
		slime.setAttached(PetAttachments.SPLIT, level.getGameTime() + SPLIT_TICKS);
		hide(slime, true);
		slime.setHealth(1.0F);
		level.playSound(null, slime.blockPosition(), SoundEvents.SLIME_DEATH, SoundSource.NEUTRAL, 1.0F, 0.8F);
		ServerPlayer owner = owner(level, slime);
		if (owner != null) {
			owner.sendSystemMessage(Component.translatable("message.cmsj_pets.slime_split", PetRoster.nameOf(slime), SPLIT_TICKS / 20));
		}
	}

	/** Called every tick for a split pet slime, instead of its normal pet logic. */
	public static void tick(Mob slime) {
		if (!(slime.level() instanceof ServerLevel level)) {
			return;
		}
		List<UUID> ids = CHILDREN.get(slime.getUUID());
		if (ids == null) {
			// Loaded again after a restart: its small slimes are gone, it joins at once.
			join(level, slime, 0.3F);
			return;
		}
		List<Mob> alive = new ArrayList<>();
		for (UUID id : ids) {
			if (level.getEntity(id) instanceof Mob child && child.isAlive()) {
				alive.add(child);
			}
		}
		if (alive.isEmpty()) {
			CHILDREN.remove(slime.getUUID());
			slime.removeAttached(PetAttachments.SPLIT);
			hide(slime, false);
			PetDowned.goDown(slime);
			return;
		}
		Mob lead = alive.getFirst();
		// It rides along with its pieces, without drifting (it has no gravity while hidden).
		slime.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
		slime.snapTo(lead.getX(), lead.getY(), lead.getZ(), lead.getYRot(), 0.0F);
		Long until = slime.getAttached(PetAttachments.SPLIT);
		if (until == null || level.getGameTime() >= until) {
			// Like the vanilla split in reverse: every small slime still standing brings back its share of health,
			// as much as it has left.
			float share = 0.0F;
			for (Mob child : alive) {
				share += child.getHealth() / child.getMaxHealth();
				level.sendParticles(ParticleTypes.ITEM_SLIME, child.getX(), child.getY(0.5), child.getZ(), 10, 0.2, 0.2, 0.2, 0.05);
				child.discard();
			}
			join(level, slime, share / ids.size());
		}
	}

	private static void join(ServerLevel level, Mob slime, float healthShare) {
		CHILDREN.remove(slime.getUUID());
		slime.removeAttached(PetAttachments.SPLIT);
		hide(slime, false);
		slime.setHealth(Math.max(1.0F, slime.getMaxHealth() * healthShare));
		level.sendParticles(ParticleTypes.ITEM_SLIME, slime.getX(), slime.getY(0.5), slime.getZ(), 30, 0.5, 0.5, 0.5, 0.1);
		level.playSound(null, slime.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 1.0F, 0.6F);
		ServerPlayer owner = owner(level, slime);
		if (owner != null) {
			owner.sendOverlayMessage(Component.translatable("message.cmsj_pets.slime_joined", PetRoster.nameOf(slime)));
		}
	}

	/** A split slime is invisible, untouchable and still: its small slimes are the ones fighting. */
	private static void hide(Mob slime, boolean hidden) {
		slime.setInvisible(hidden);
		slime.setNoAi(hidden);
		slime.setSilent(hidden);
		slime.setNoGravity(hidden);
		slime.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
		if (hidden) {
			slime.setTarget(null);
			slime.setCustomNameVisible(false);
		} else {
			Pets.showName(slime);
		}
	}

	private static @Nullable ServerPlayer owner(ServerLevel level, Mob slime) {
		PetData data = Pets.get(slime);
		return data == null ? null : level.getServer().getPlayerList().getPlayer(data.owner());
	}
}
