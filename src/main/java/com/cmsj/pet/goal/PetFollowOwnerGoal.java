package com.cmsj.pet.goal;

import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.combat.SlimeKind;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * Follows the owner like a tamed wolf, for any mob.
 * Gives way to the mob's own attack goals while it is fighting near the owner.
 */
public class PetFollowOwnerGoal extends Goal implements PetGoal {
	private static final double TELEPORT_DISTANCE = 16.0;
	/** Fliers cover ground fast and in a straight line: they get twice the range before being brought to the owner. */
	public static final double FLYER_TELEPORT_DISTANCE = 32.0;
	private static final double LEASH_WHILE_FIGHTING = 20.0;

	private final Mob mob;
	private final double speed;
	private final float startDistance;
	private final float stopDistance;
	private @Nullable Player owner;
	private int timeToRecalcPath;

	public PetFollowOwnerGoal(Mob mob, double speed, float startDistance, float stopDistance) {
		this.mob = mob;
		this.speed = speed;
		this.startDistance = startDistance;
		this.stopDistance = stopDistance;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		// A pet riding another pet (a skeleton on a skeleton horse) steers it to the owner; any other passenger is carried.
		if (Pets.getOrder(mob) != PetOrder.FOLLOW || mob.isPassenger() && mob.getControlledVehicle() == null || mob.isLeashed()) {
			return false;
		}
		Player owner = Pets.getOwner(mob);
		if (owner == null || owner.isSpectator()) {
			return false;
		}
		double distSqr = mob.distanceToSqr(owner);
		if (isFighting() && distSqr < LEASH_WHILE_FIGHTING * LEASH_WHILE_FIGHTING) {
			return false;
		}
		if (distSqr < startDistance * startDistance) {
			return false;
		}
		this.owner = owner;
		return true;
	}

	@Override
	public boolean canContinueToUse() {
		if (owner == null || owner.isRemoved() || Pets.getOrder(mob) != PetOrder.FOLLOW) {
			return false;
		}
		double distSqr = mob.distanceToSqr(owner);
		if (isFighting() && distSqr < LEASH_WHILE_FIGHTING * LEASH_WHILE_FIGHTING) {
			return false;
		}
		// Slimes are steered, not pathed: they have no navigation to wait for.
		return (mob instanceof AbstractCubeMob || !mob.getNavigation().isDone())
				&& distSqr > stopDistance * stopDistance;
	}

	/** Slimes are steered every tick: their move control forgets the wanted movement after each tick. */
	@Override
	public boolean requiresUpdateEveryTick() {
		return mob instanceof AbstractCubeMob;
	}

	@Override
	public void start() {
		timeToRecalcPath = 0;
	}

	@Override
	public void stop() {
		owner = null;
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		if (owner == null) {
			return;
		}
		mob.getLookControl().setLookAt(owner, 10.0F, mob.getMaxHeadXRot());
		double teleport = teleportDistance(mob);
		if (mob.distanceToSqr(owner) <= teleport * teleport && SlimeKind.steer(mob, owner, 1.0)) {
			return;
		}
		if (--timeToRecalcPath > 0) {
			return;
		}
		timeToRecalcPath = adjustedTickDelay(10);
		if (mob.distanceToSqr(owner) > teleport * teleport) {
			tryTeleportToOwner(owner);
		} else {
			mob.getNavigation().moveTo(owner, speed);
		}
	}

	/** Whether the mob flies: bees, parrots, allays, vexes, blazes, phantoms. */
	public static boolean flies(Mob mob) {
		return mob.getNavigation() instanceof FlyingPathNavigation || mob instanceof Vex || mob instanceof Blaze || mob instanceof Phantom;
	}

	/** How far the owner can be before the pet is brought to them. */
	public static double teleportDistance(Mob mob) {
		return flies(mob) ? FLYER_TELEPORT_DISTANCE : TELEPORT_DISTANCE;
	}

	private boolean isFighting() {
		return mob.getTarget() != null && mob.getTarget().isAlive();
	}

	private void tryTeleportToOwner(Player owner) {
		BlockPos ownerPos = owner.blockPosition();
		for (int attempt = 0; attempt < 10; attempt++) {
			int dx = mob.getRandom().nextIntBetweenInclusive(-3, 3);
			int dz = mob.getRandom().nextIntBetweenInclusive(-3, 3);
			if (Math.abs(dx) < 2 && Math.abs(dz) < 2) {
				continue;
			}
			int dy = mob.getRandom().nextIntBetweenInclusive(-1, 1);
			BlockPos pos = ownerPos.offset(dx, dy, dz);
			if (canTeleportTo(pos)) {
				Entity mover = mob.getControlledVehicle() != null ? mob.getControlledVehicle() : mob;
				mover.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, mover.getYRot(), mover.getXRot());
				mob.getNavigation().stop();
				return;
			}
		}
	}

	private boolean canTeleportTo(BlockPos pos) {
		if (WalkNodeEvaluator.getPathTypeStatic(mob, pos) != PathType.WALKABLE) {
			return false;
		}
		BlockPos delta = pos.subtract(mob.blockPosition());
		return mob.level().noCollision(mob, mob.getBoundingBox().move(delta));
	}
}
