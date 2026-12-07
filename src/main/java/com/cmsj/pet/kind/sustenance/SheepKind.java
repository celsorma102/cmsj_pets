package com.cmsj.pet.kind.sustenance;

import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;

/** Sheep, the protector: endless wool, wool mantle and wool cloud. */
public final class SheepKind extends SustenanceKind {
	public static final int WOOL_MANTLE_COOLDOWN = 600;
	public static final double WOOL_MANTLE_BASE = 16.0;
	public static final int WOOL_CLOUD_COOLDOWN = 300;

	/** Owner -> game time when the wool mantle is charged again. */
	private static final Map<UUID, Long> MANTLE = new HashMap<>();

	public SheepKind() {
		super(SkillTrees.SHEEP);
	}

	private static DyeColor color(Mob pet) {
		return pet instanceof Sheep sheep ? sheep.getColor() : DyeColor.WHITE;
	}

	@Override
	public ItemStack common(Mob pet) {
		return new ItemStack(Items.WOOL.pick(color(pet)));
	}

	@Override
	public ItemStack rare(Mob pet) {
		return new ItemStack(Items.BED.pick(color(pet)));
	}

	/** Endless wool: carpets now and then. */
	@Override
	public void extras(ServerLevel level, Mob sheep, List<ItemStack> items) {
		if (has(sheep, PetStat.ENDLESS_WOOL) && sheep.getRandom().nextFloat() < 0.25F) {
			items.add(new ItemStack(Items.CARPET.pick(color(sheep)), 2));
		}
	}

	/** Endless wool: the wool grows back at once. */
	@Override
	public void tick(ServerLevel level, Mob pet) {
		if (pet instanceof Sheep sheep && time(pet) % 20 == 0 && has(pet, PetStat.ENDLESS_WOOL) && sheep.isSheared()) {
			sheep.setSheared(false);
		}
	}

	/** Wool mantle: the owner's next hit is absorbed whole, then it charges again for 30 s. */
	@Override
	public boolean allowOwnerDamage(ServerLevel level, Mob sheep, ServerPlayer owner, DamageSource source, float amount) {
		long now = level.getGameTime();
		double range = aura(sheep, WOOL_MANTLE_BASE);
		if (!has(sheep, PetStat.WOOL_MANTLE) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || amount <= 0.0F
				|| sheep.distanceToSqr(owner) > range * range || now < MANTLE.getOrDefault(owner.getUUID(), 0L)) {
			return true;
		}
		MANTLE.put(owner.getUUID(), now + WOOL_MANTLE_COOLDOWN);
		level.sendParticles(ParticleTypes.CLOUD, owner.getX(), owner.getY(0.5), owner.getZ(), 15, 0.4, 0.5, 0.4, 0.02);
		level.playSound(null, owner.blockPosition(), SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 1.0F, 1.0F);
		return false;
	}

	/** Test helper: charges the owner's mantle at once. */
	public static void resetMantle(Player owner) {
		MANTLE.remove(owner.getUUID());
	}

	/** Wool cloud: hit, the sheep blinds the enemies around and hides. */
	@Override
	public void afterHurt(ServerLevel level, Mob sheep, DamageSource source, float damage) {
		if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == sheep || Pets.sameTeam(sheep, attacker)
				|| !PetCooldowns.use(sheep, PetStat.WOOL_CLOUD, WOOL_CLOUD_COOLDOWN)) {
			return;
		}
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, sheep.getBoundingBox().inflate(4.0),
				entity -> entity.isAlive() && !Pets.sameTeam(sheep, entity) && !(entity instanceof Player))) {
			effect(near, MobEffects.BLINDNESS, 60, 0);
			effect(near, MobEffects.SLOWNESS, 60, 1);
			if (near instanceof Mob mob && mob.getTarget() == sheep) {
				mob.setTarget(null);
			}
		}
		effect(sheep, MobEffects.INVISIBILITY, duration(sheep, 80), 0);
		level.sendParticles(ParticleTypes.CLOUD, sheep.getX(), sheep.getY(0.5), sheep.getZ(), 40, 1.5, 0.8, 1.5, 0.02);
		level.playSound(null, sheep.blockPosition(), SoundEvents.WOOL_BREAK, SoundSource.NEUTRAL, 1.0F, 0.8F);
	}
}
