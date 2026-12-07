package com.cmsj.pet.kind.mount;

import com.cmsj.pet.kind.PetMounts;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.isEnemyOf;

/** Horse, the warhorse: gallop, trample and rider guard. */
public final class HorseKind extends MountKind {
	public static final int GALLOP_COOLDOWN = 400;
	public static final float TRAMPLE_DAMAGE = 4.0F;
	public static final float RIDER_GUARD = 0.3F;

	/** Victim -> game time until which it can't be trampled again. */
	private static final Map<UUID, Long> TRAMPLED = new HashMap<>();

	public HorseKind() {
		super(SkillTrees.HORSE);
	}

	@Override
	public void init() {
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> TRAMPLED.remove(victim.getUUID()));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 6000 == 0) {
				TRAMPLED.clear();
			}
		});
	}

	@Override
	public void tick(ServerLevel level, Mob horse) {
		if (PetMounts.ownerRiding(horse) == null) {
			return;
		}
		tryTrample(horse);
		// Gallop: a burst of speed now and then.
		if (PetCooldowns.use(horse, PetStat.GALLOP, GALLOP_COOLDOWN)) {
			effect(horse, MobEffects.SPEED, 80, 2);
			level.playSound(null, horse.blockPosition(), SoundEvents.HORSE_GALLOP, SoundSource.NEUTRAL, 1.0F, 1.0F);
		}
	}

	/** Trample: a ridden pet horse running into enemies hurts and pushes them. */
	public static void tryTrample(Mob horse) {
		if (!(horse.level() instanceof ServerLevel level) || !has(horse, PetStat.TRAMPLE)) {
			return;
		}
		Vec3 motion = horse.getDeltaMovement();
		double moved = Math.max(motion.horizontalDistance(), Math.hypot(horse.getX() - horse.xo, horse.getZ() - horse.zo));
		if (moved < 0.15) {
			return;
		}
		long now = level.getGameTime();
		DamageSource source = level.damageSources().mobAttack(horse);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, horse.getBoundingBox().inflate(0.5),
				entity -> entity != horse && isEnemyOf(horse, entity))) {
			if (now < TRAMPLED.getOrDefault(victim.getUUID(), 0L)) {
				continue;
			}
			TRAMPLED.put(victim.getUUID(), now + 20);
			victim.hurtServer(level, source, TRAMPLE_DAMAGE);
			victim.knockback(1.0, horse.getX() - victim.getX(), horse.getZ() - victim.getZ(), source, TRAMPLE_DAMAGE);
		}
	}

	/** Rider guard: the owner riding takes less damage. */
	@Override
	protected float guard(ServerLevel level, Mob horse, boolean mountHit, DamageSource source, float damage) {
		return !mountHit && has(horse, PetStat.RIDER_GUARD) ? damage * (1.0F - RIDER_GUARD) : damage;
	}
}
