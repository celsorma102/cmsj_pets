package com.cmsj.pet;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.kind.PetKindEvents;
import com.cmsj.pet.roster.PetKeeper;
import com.cmsj.pet.roster.PetRecord;
import com.cmsj.pet.roster.PetRoster;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Pets don't die: a lethal hit puts them down.
 * <ul>
 *     <li>A downed pet lies on the ground with 1 health, can't act and can't be hurt or targeted.</li>
 *     <li>The owner revives it by crouching next to it for {@link #reviveTicks()} (10 s). Moving away resets the
 *     progress; while it is being revived the downed timer is paused.</li>
 *     <li>After {@link #downedTicks()} (1 min) without help the pet is knocked out: it goes to the owner's stored
 *     pets and can't be summoned for {@link #recoveryTicks()} (5 min), while it rests.</li>
 *     <li>{@code /kill} still kills a pet for good. Falling into the void knocks it out right away.</li>
 * </ul>
 * Undying skills ({@link com.cmsj.pet.skill.PetAbilities}) run first and keep the pet standing.
 */
public final class PetDowned {
	/** Time a downed pet waits for help (config: downed_seconds). */
	public static int downedTicks() {
		return PetConfig.get().downedSeconds() * 20;
	}

	/** Crouching time to revive (config: revive_seconds). */
	public static int reviveTicks() {
		return PetConfig.get().reviveSeconds() * 20;
	}

	/** Rest of a knocked out pet (config: knockout_minutes). */
	public static int recoveryTicks() {
		return PetConfig.get().knockoutMinutes() * 1200;
	}
	public static final double REVIVE_RANGE = 2.5;
	/** Share of max health a revived pet stands up with. */
	public static final float REVIVED_HEALTH = 0.3F;
	/** The owner sees the countdown in the action bar within this distance. */
	private static final double NOTIFY_RANGE = 24.0;

	/** Pet -> revive progress in ticks. */
	private static final Map<UUID, Integer> PROGRESS = new HashMap<>();

	private PetDowned() {
	}

	/** Phase of the death check that downs a pet: after the default phase, where abilities that keep a pet alive run. */
	public static final Identifier DOWNED_PHASE = Cmsj_pets.id("downed");

	public static void init() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!isDowned(entity) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
		// Undying, Nine lives, Split… register in the default phase; whatever order they are registered in, they run first.
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(Event.DEFAULT_PHASE, DOWNED_PHASE);
		ServerLivingEntityEvents.ALLOW_DEATH.register(DOWNED_PHASE, PetDowned::allowDeath);
	}

	public static boolean isDowned(@Nullable Entity entity) {
		return entity instanceof Mob mob && mob.hasAttached(PetAttachments.DOWNED);
	}

	/** Ticks before a downed pet is knocked out; 0 when it is standing. */
	public static int ticksLeft(Mob pet) {
		Integer left = pet.getAttached(PetAttachments.DOWNED);
		return left == null ? 0 : Math.max(1, left);
	}

	public static int reviveProgress(Mob pet) {
		return PROGRESS.getOrDefault(pet.getUUID(), 0);
	}

	private static boolean allowDeath(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof Mob pet) || !Pets.isPet(pet) || PetMinions.isMinion(pet) || source.is(DamageTypes.GENERIC_KILL) || isDowned(pet)) {
			return true;
		}
		if (source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
			// No ground to lie on: knocked out at once, if the owner is here to take it.
			return !knockOut(pet);
		}
		goDown(pet);
		return false;
	}

	// ---------------------------------------------------------------- states

	public static void goDown(Mob pet) {
		if (!(pet.level() instanceof ServerLevel level)) {
			return;
		}
		pet.setHealth(1.0F);
		pet.setAttached(PetAttachments.DOWNED, downedTicks());
		PROGRESS.remove(pet.getUUID());
		pet.ejectPassengers();
		pet.stopRiding();
		pet.setTarget(null);
		pet.setAggressive(false);
		pet.getNavigation().stop();
		pet.stopUsingItem();
		pet.clearFire();
		if (pet instanceof Creeper creeper) {
			creeper.setSwellDir(-1);
		}
		level.playSound(null, pet.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.NEUTRAL, 1.0F, 0.6F);
		level.sendParticles(ParticleTypes.POOF, pet.getX(), pet.getY(0.3), pet.getZ(), 12, pet.getBbWidth() / 2.0, 0.2, pet.getBbWidth() / 2.0, 0.02);
		ServerPlayer owner = PetHelpers.owner(pet);
		if (owner != null) {
			owner.sendSystemMessage(Component.translatable("message.cmsj_pets.downed", PetRoster.nameOf(pet), downedTicks() / 20));
		}
	}

	public static void revive(Mob pet) {
		if (!(pet.level() instanceof ServerLevel level) || !isDowned(pet)) {
			return;
		}
		pet.removeAttached(PetAttachments.DOWNED);
		PROGRESS.remove(pet.getUUID());
		pet.setHealth(Math.max(1.0F, pet.getMaxHealth() * REVIVED_HEALTH));
		pet.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 1));
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pet.getX(), pet.getY(0.5), pet.getZ(), 20,
				pet.getBbWidth() / 2.0, pet.getBbHeight() / 2.0, pet.getBbWidth() / 2.0, 0.1);
		level.playSound(null, pet.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.5F, 1.0F);
		ServerPlayer owner = PetHelpers.owner(pet);
		if (owner != null) {
			owner.sendOverlayMessage(Component.translatable("message.cmsj_pets.revived", PetRoster.nameOf(pet)));
		}
	}

	/**
	 * Sends a downed pet to its owner's stored pets for {@link #recoveryTicks()}.
	 *
	 * @return false if the owner is offline (the pet stays down until they come back)
	 */
	public static boolean knockOut(Mob pet) {
		ServerPlayer owner = PetHelpers.owner(pet);
		if (owner == null) {
			return false;
		}
		PetRecord record = PetRoster.find(owner, pet.getUUID()).orElseGet(() -> PetRoster.recordOf(pet));
		pet.removeAttached(PetAttachments.DOWNED);
		PROGRESS.remove(pet.getUUID());
		pet.setHealth(1.0F);
		pet.clearFire();
		pet.removeAllEffects();
		PetKeeper.storeNow(owner, pet, record);
		long recoverAt = owner.level().getServer().overworld().getGameTime() + recoveryTicks();
		PetRoster.find(owner, pet.getUUID()).ifPresent(stored -> PetRoster.put(owner, stored.withRecoverAt(recoverAt)));
		owner.sendSystemMessage(Component.translatable("message.cmsj_pets.knocked_out", PetRoster.nameOf(pet), recoveryTicks() / 1200));
		PetRoster.sync(owner, false);
		return true;
	}

	// ---------------------------------------------------------------- tick

	/** Called every server tick for a downed pet, instead of the normal pet tick. */
	public static void tick(Mob pet) {
		if (!(pet.level() instanceof ServerLevel level) || !pet.isAlive()) {
			return;
		}
		int left = pet.getAttachedOrElse(PetAttachments.DOWNED, downedTicks());
		if (PetKindEvents.getUpAlone(pet, left)) {
			return;
		}
		pet.setTarget(null);
		ServerPlayer owner = PetHelpers.owner(pet);
		boolean reviving = owner != null && owner.isAlive() && !owner.isSpectator() && owner.level() == level
				&& owner.isShiftKeyDown() && owner.distanceToSqr(pet) <= REVIVE_RANGE * REVIVE_RANGE;

		if (reviving) {
			int progress = PROGRESS.merge(pet.getUUID(), 1, Integer::sum);
			if (progress % 10 == 0) {
				level.sendParticles(ParticleTypes.HEART, pet.getX(), pet.getY(0.6), pet.getZ(), 1, 0.3, 0.2, 0.3, 0.0);
			}
			if (progress >= reviveTicks()) {
				revive(pet);
				return;
			}
			if (progress % 4 == 0) {
				owner.sendOverlayMessage(Component.translatable("message.cmsj_pets.reviving", PetRoster.nameOf(pet),
						bar(progress, reviveTicks()), progress * 100 / reviveTicks()));
			}
			return; // The downed timer waits while the pet is being revived.
		}
		if (PROGRESS.remove(pet.getUUID()) != null && owner != null) {
			owner.sendOverlayMessage(Component.translatable("message.cmsj_pets.revive_stopped", PetRoster.nameOf(pet)));
		}

		if (pet.tickCount % 20 == 0) {
			level.sendParticles(ParticleTypes.SMOKE, pet.getX(), pet.getY(0.4), pet.getZ(), 2, 0.2, 0.1, 0.2, 0.01);
			if (owner != null && owner.level() == level && owner.distanceToSqr(pet) <= NOTIFY_RANGE * NOTIFY_RANGE) {
				owner.sendOverlayMessage(Component.translatable("message.cmsj_pets.downed.countdown", PetRoster.nameOf(pet),
						(left + 19) / 20));
			}
		}
		if (left > 1) {
			pet.setAttached(PetAttachments.DOWNED, left - 1);
		} else {
			// Time is up. With the owner offline the pet waits on the ground until they come back.
			knockOut(pet);
		}
	}

	private static String bar(int progress, int total) {
		int filled = Math.round(10.0F * progress / total);
		return "■".repeat(filled) + "□".repeat(10 - filled);
	}
}
