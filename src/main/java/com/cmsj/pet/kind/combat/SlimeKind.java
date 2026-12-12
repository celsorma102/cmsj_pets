package com.cmsj.pet.kind.combat;

import com.cmsj.mixin.CubeMobAccessor;
import com.cmsj.mixin.CubeMobMoveControlAccessor;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;

import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.fightTarget;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.isEnemyOf;

/**
 * Slime: crush, split and sticky body; when it would die it splits for a while instead (see {@link SlimeSplit}).
 * Vanilla slimes only hurt players and iron golems by touch, so a pet slime hurts its target by touch, and it is
 * steered towards its owner (slimes jump where they face and ignore paths).
 */
public final class SlimeKind implements PetKind {
	public static final int SPLIT_COOLDOWN = 400;
	public static final int SPLIT_LIFE = 300;
	public static final int STICKY_COOLDOWN = 60;

	/** Slime -> was it on the ground last tick (to see it land). */
	private static final Map<UUID, Boolean> ON_GROUND = new HashMap<>();

	@Override
	public SkillTree tree() {
		return SkillTrees.get("slime");
	}

	@Override
	public void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 6000 == 0) {
				ON_GROUND.clear();
			}
		});
	}

	@Override
	public void tick(ServerLevel level, Mob pet) {
		if (!(pet instanceof AbstractCubeMob slime)) {
			return;
		}
		LivingEntity target = touchTarget(slime);
		boolean onGround = slime.onGround();
		Boolean wasOnGround = ON_GROUND.put(slime.getUUID(), onGround);
		if (onGround && Boolean.FALSE.equals(wasOnGround) && target != null && has(slime, PetStat.CRUSH)) {
			crush(level, slime);
		}
		if (target != null && !PetMinions.isMinion(slime) && PetCooldowns.use(slime, PetStat.SPLIT, SPLIT_COOLDOWN)) {
			split(level, slime, target);
		}
	}

	/**
	 * Vanilla slimes and magma cubes only hurt players and iron golems they touch: a pet one hurts whatever it fights.
	 * Returns the target it fights, if any.
	 */
	public static @Nullable LivingEntity touchTarget(AbstractCubeMob slime) {
		LivingEntity target = fightTarget(slime);
		if (target != null && slime.getBoundingBox().inflate(0.2).intersects(target.getBoundingBox())) {
			((CubeMobAccessor) slime).cmsj$dealDamage(target);
		}
		return target;
	}

	/**
	 * Steers a pet slime: slimes jump where they face and ignore paths. Called by the follow goal instead of the
	 * navigation.
	 */
	public static boolean steer(Mob mob, Entity towards, double speed) {
		if (!(mob instanceof AbstractCubeMob) || !(mob.getMoveControl() instanceof CubeMobMoveControlAccessor control)) {
			return false;
		}
		float yRot = (float) (Mth.atan2(towards.getZ() - mob.getZ(), towards.getX() - mob.getX()) * Mth.RAD_TO_DEG) - 90.0F;
		control.cmsj$setDirection(yRot, false);
		control.cmsj$setWantedMovement(speed);
		return true;
	}

	/** Crush: landing near enemies hurts and slows them. */
	private static void crush(ServerLevel level, AbstractCubeMob slime) {
		double radius = 1.0 + slime.getBbWidth();
		float damage = (float) slime.getAttributeValue(Attributes.ATTACK_DAMAGE);
		DamageSource source = level.damageSources().mobAttack(slime);
		boolean any = false;
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, slime.getBoundingBox().inflate(radius, 0.5, radius),
				entity -> isEnemyOf(slime, entity))) {
			near.hurtServer(level, source, damage);
			effect(near, MobEffects.SLOWNESS, 40, 1);
			any = true;
		}
		if (any) {
			level.sendParticles(ParticleTypes.ITEM_SLIME, slime.getX(), slime.getY(), slime.getZ(), 40, radius / 2.0, 0.1, radius / 2.0, 0.1);
			level.playSound(null, slime.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 1.0F, 0.6F);
		}
	}

	/** Split (the skill): two small slimes join the fight for a while. */
	private static void split(ServerLevel level, AbstractCubeMob slime, LivingEntity target) {
		PetData data = Pets.get(slime);
		if (data == null) {
			return;
		}
		int size = Math.max(1, slime.getSize() / 2);
		for (int i = 0; i < 2; i++) {
			Mob minion = PetMinions.spawn(level, EntityTypes.SLIME, data.owner(), slime.position().add(i == 0 ? 0.7 : -0.7, 0.3, 0.0), SPLIT_LIFE, target);
			if (minion instanceof AbstractCubeMob small) {
				small.setSize(size, true);
				PetLevels.refresh(small);
				small.setHealth(small.getMaxHealth());
			}
		}
		level.playSound(null, slime.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 1.0F, 1.4F);
	}

	/** A split slime can't be hurt (only {@code /kill} and the void reach it). */
	@Override
	public boolean allowDamage(ServerLevel level, Mob slime, DamageSource source, float amount) {
		return SlimeSplit.allowDamage(slime, source);
	}

	@Override
	public boolean allowDeath(ServerLevel level, Mob slime, DamageSource source, float amount) {
		return SlimeSplit.allowDeath(level, slime, source);
	}

	/** Sticky body: whoever hits the slime in close combat gets stuck. */
	@Override
	public void afterHurt(ServerLevel level, Mob slime, DamageSource source, float damage) {
		if (!(source.getEntity() instanceof LivingEntity hitter) || hitter == slime || Pets.sameTeam(slime, hitter)
				|| source.getDirectEntity() != hitter || !PetCooldowns.use(slime, PetStat.STICKY_BODY, STICKY_COOLDOWN)) {
			return;
		}
		effect(hitter, MobEffects.SLOWNESS, 40, 3);
		effect(hitter, MobEffects.WEAKNESS, 40, 0);
		level.sendParticles(ParticleTypes.ITEM_SLIME, hitter.getX(), hitter.getY(0.5), hitter.getZ(), 20, 0.3, 0.4, 0.3, 0.05);
	}
}
