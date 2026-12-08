package com.cmsj.pet.kind.combat;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GolemRandomStrollInVillageGoal;
import net.minecraft.world.entity.ai.goal.MoveBackToVillageGoal;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.isEnemyOf;
import static com.cmsj.pet.PetHelpers.melee;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Iron golem: seismic slam, taunt and iron skin. A pet golem follows its owner instead of going back to its village. */
public final class IronGolemKind implements PetKind {
	public static final int SLAM_COOLDOWN = 160;
	public static final double SLAM_RADIUS = 3.5;
	public static final float SLAM_SHARE = 0.5F;
	public static final int TAUNT_INTERVAL = 40;
	public static final double TAUNT_RANGE = 16.0;
	public static final int IRON_SKIN_COOLDOWN = 1200;
	public static final float IRON_SKIN_HEALTH = 0.3F;
	public static final double OWNER_RANGE = 16.0;

	@Override
	public SkillTree tree() {
		return SkillTrees.get("iron_golem");
	}

	@Override
	public void prepare(Mob pet) {
		((MobAccessor) pet).cmsj$getGoalSelector().removeAllGoals(goal -> goal instanceof MoveBackToVillageGoal
				|| goal instanceof GolemRandomStrollInVillageGoal);
	}

	@Override
	public void tick(ServerLevel level, Mob pet) {
		if (pet.tickCount % TAUNT_INTERVAL == 0 && has(pet, PetStat.TAUNT)) {
			taunt(level, pet);
		}
	}

	/** Monsters going for the owner (or the owner's other pets) turn to the golem. */
	public static int taunt(ServerLevel level, Mob golem) {
		ServerPlayer owner = nearOwner(golem, OWNER_RANGE);
		if (owner == null) {
			return 0;
		}
		int taunted = 0;
		for (Mob mob : level.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(TAUNT_RANGE), mob -> mob.isAlive()
				&& !Pets.sameTeam(golem, mob) && mob.getTarget() != null && mob.getTarget() != golem && Pets.sameTeam(golem, mob.getTarget()))) {
			mob.setTarget(golem);
			level.sendParticles(ParticleTypes.ANGRY_VILLAGER, mob.getX(), mob.getEyeY() + 0.3, mob.getZ(), 1, 0.1, 0.1, 0.1, 0.0);
			taunted++;
		}
		if (taunted > 0) {
			level.playSound(null, golem.blockPosition(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.NEUTRAL, 0.8F, 0.7F);
		}
		return taunted;
	}

	/** Seismic slam: a melee hit also hurts and launches the enemies around the victim. */
	@Override
	public void afterHit(ServerLevel level, Mob golem, LivingEntity victim, DamageSource source, float damage) {
		if (!melee(source) || !PetCooldowns.use(golem, PetStat.SEISMIC_SLAM, SLAM_COOLDOWN)) {
			return;
		}
		for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(SLAM_RADIUS),
				entity -> entity != victim && isEnemyOf(golem, entity))) {
			entity.hurtServer(level, level.damageSources().mobAttack(golem), damage * SLAM_SHARE);
			entity.setDeltaMovement(entity.getDeltaMovement().add(0.0, 0.5, 0.0));
		}
		level.sendParticles(ParticleTypes.EXPLOSION, victim.getX(), victim.getY(), victim.getZ(), 3, 1.0, 0.1, 1.0, 0.0);
		level.playSound(null, victim.blockPosition(), SoundEvents.MACE_SMASH_GROUND, SoundSource.NEUTRAL, 1.0F, 0.8F);
	}

	/** Iron skin: low on health, the golem hardens. */
	@Override
	public void afterHurt(ServerLevel level, Mob golem, DamageSource source, float damage) {
		if (golem.getHealth() < golem.getMaxHealth() * IRON_SKIN_HEALTH && PetCooldowns.use(golem, PetStat.IRON_SKIN, IRON_SKIN_COOLDOWN)) {
			effect(golem, MobEffects.RESISTANCE, 160, 1);
			effect(golem, MobEffects.ABSORPTION, 300, 1);
			level.playSound(null, golem.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.8F, 0.8F);
		}
	}
}
