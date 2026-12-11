package com.cmsj.pet.goal;

import com.cmsj.pet.PetDowned;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;

/**
 * Sustenance pets run from mobs that have them as a target, before the first blow lands. The run is a multiple of
 * the pet's own speed, so a fast pet outruns more. A pet told to stay goes back to its spot afterwards (a following
 * pet returns to its owner on its own). Runs above everything else the pet does, the stay order included.
 */
public class PetFleeGoal extends Goal implements PetGoal {
	/** Mobs hunting the pet this close make it run. */
	public static final double ALARM_RANGE = 12.0;
	/** The pet keeps running while a hunter is closer than this. */
	public static final double SAFE_RANGE = 16.0;
	/** Multiplier of the pet's own movement speed. */
	public static final double SPEED = 1.3;
	private static final int SCAN_INTERVAL = 10;
	private static final int RETURN_TICKS = 400;

	private final PathfinderMob pet;
	private @Nullable Mob hunter;
	private @Nullable Vec3 home;
	private boolean returning;
	private int returnDeadline;

	public PetFleeGoal(PathfinderMob pet) {
		this.pet = pet;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		if ((pet.tickCount + pet.getId()) % SCAN_INTERVAL != 0 || !pet.isAlive() || PetDowned.isDowned(pet) || pet.isPassenger()) {
			return false;
		}
		hunter = nearestHunter(ALARM_RANGE);
		return hunter != null;
	}

	@Override
	public void start() {
		home = Pets.getOrder(pet) == PetOrder.STAY ? pet.position() : null;
		returning = false;
		runFrom(hunter);
	}

	@Override
	public boolean canContinueToUse() {
		return pet.isAlive() && (returning ? !pet.getNavigation().isDone() && pet.tickCount < returnDeadline : hunter != null);
	}

	@Override
	public void tick() {
		if ((pet.tickCount + pet.getId()) % SCAN_INTERVAL != 0) {
			return;
		}
		Mob found = nearestHunter(SAFE_RANGE);
		if (found != null) {
			hunter = found;
			returning = false;
			if (pet.getNavigation().isDone() || pet.tickCount % (SCAN_INTERVAL * 2) == 0) {
				runFrom(found);
			}
		} else if (!returning && home != null && pet.position().distanceToSqr(home) > 4.0) {
			hunter = null;
			returning = true;
			returnDeadline = pet.tickCount + RETURN_TICKS;
			pet.getNavigation().moveTo(home.x, home.y, home.z, 1.0);
		} else if (!returning) {
			hunter = null;
		}
	}

	@Override
	public void stop() {
		hunter = null;
		home = null;
		returning = false;
		pet.getNavigation().stop();
	}

	/** The closest hostile mob within {@code range} that has this pet as its target. */
	private @Nullable Mob nearestHunter(double range) {
		return pet.level().getEntitiesOfClass(Mob.class, pet.getBoundingBox().inflate(range),
						mob -> mob != pet && mob.isAlive() && mob.getTarget() == pet && !Pets.sameTeam(mob, pet)).stream()
				.min(Comparator.comparingDouble(pet::distanceToSqr)).orElse(null);
	}

	private void runFrom(@Nullable Mob threat) {
		if (threat == null) {
			return;
		}
		Vec3 away = DefaultRandomPos.getPosAway(pet, 16, 7, threat.position());
		if (away == null) {
			Vec3 flat = pet.position().subtract(threat.position()).multiply(1.0, 0.0, 1.0);
			away = pet.position().add(flat.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : flat.normalize().scale(10.0));
		}
		pet.getNavigation().moveTo(away.x, away.y, away.z, SPEED);
	}
}
