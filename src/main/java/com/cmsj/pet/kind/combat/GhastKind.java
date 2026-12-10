package com.cmsj.pet.kind.combat;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.goal.PetFollowOwnerGoal;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.fightTarget;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.isEnemyOf;
import static com.cmsj.pet.PetHelpers.owner;

/**
 * Ghast: greater fireball (fireball mixin), sky watch and rebound. Too big for caves, it follows its owner through the
 * air, hovering above them, and when far it appears above them if there is room.
 */
public final class GhastKind implements PetKind {
	public static final double HOVER_HEIGHT = 6.0;
	public static final double FOLLOW_START = 10.0;
	public static final double TELEPORT_DISTANCE = 40.0;
	public static final double SKY_WATCH_RANGE = 24.0;
	public static final double REBOUND_RANGE = 4.0;
	public static final double REBOUND_SPEED = 1.2;

	@Override
	public SkillTree tree() {
		return SkillTrees.get("ghast");
	}

	/** The vanilla wandering and the ground follow goal don't fit a flying giant: it follows through {@link #tick}. */
	@Override
	public void prepare(Mob pet) {
		((MobAccessor) pet).cmsj$getGoalSelector()
				.removeAllGoals(goal -> goal instanceof Ghast.RandomFloatAroundGoal || goal instanceof PetFollowOwnerGoal);
	}

	@Override
	public void tick(ServerLevel level, Mob ghast) {
		follow(level, ghast);
		if (has(ghast, PetStat.REBOUND)) {
			rebound(level, ghast);
		}
		// Sky watch: the enemies around glow.
		if (ghast.tickCount % 40 == 0 && has(ghast, PetStat.SKY_WATCH)) {
			for (LivingEntity enemy : level.getEntitiesOfClass(LivingEntity.class, ghast.getBoundingBox().inflate(SKY_WATCH_RANGE),
					entity -> isEnemyOf(ghast, entity))) {
				effect(enemy, MobEffects.GLOWING, 60, 0);
			}
		}
	}

	private static void follow(ServerLevel level, Mob ghast) {
		ServerPlayer owner = owner(ghast);
		if (owner == null || owner.level() != level || Pets.getOrder(ghast) != PetOrder.FOLLOW) {
			return;
		}
		Vec3 hover = owner.position().add(0.0, HOVER_HEIGHT, 0.0);
		double distance = ghast.position().distanceTo(hover);
		if (distance > TELEPORT_DISTANCE) {
			if (ghast.tickCount % 20 == 0) {
				appearAbove(level, ghast, owner);
			}
		} else if (distance > FOLLOW_START && ghast.tickCount % 10 == 0 && (fightTarget(ghast) == null || distance > SKY_WATCH_RANGE)) {
			ghast.getMoveControl().setWantedPosition(hover.x, hover.y, hover.z, 1.0);
		}
	}

	/** Appears above the owner, where its body fits. */
	private static void appearAbove(ServerLevel level, Mob ghast, ServerPlayer owner) {
		for (double up : new double[]{HOVER_HEIGHT, HOVER_HEIGHT + 3.0, 3.0}) {
			Vec3 spot = owner.position().add(0.0, up, 0.0);
			AABB box = ghast.getDimensions(ghast.getPose()).makeBoundingBox(spot);
			if (level.noCollision(ghast, box)) {
				ghast.snapTo(spot.x, spot.y, spot.z, ghast.getYRot(), ghast.getXRot());
				ghast.getMoveControl().setWantedPosition(spot.x, spot.y, spot.z, 1.0);
				return;
			}
		}
	}

	/** Rebound: fireballs of others flying at it turn back to whoever sent them. */
	private static void rebound(ServerLevel level, Mob ghast) {
		for (LargeFireball fireball : level.getEntitiesOfClass(LargeFireball.class, ghast.getBoundingBox().inflate(REBOUND_RANGE),
				fireball -> fireball.getOwner() != null && fireball.getOwner() != ghast && !Pets.sameTeam(ghast, fireball.getOwner()))) {
			Entity sender = fireball.getOwner();
			Vec3 back = sender.getEyePosition().subtract(fireball.position()).normalize();
			fireball.setDeltaMovement(back.scale(REBOUND_SPEED));
			fireball.setOwner(ghast);
			fireball.syncVelocity = true;
		}
	}
}
