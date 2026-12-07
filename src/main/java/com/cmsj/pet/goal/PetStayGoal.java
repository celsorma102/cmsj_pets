package com.cmsj.pet.goal;

import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Keeps the pet in place while its order is {@link PetOrder#STAY}. */
public class PetStayGoal extends Goal implements PetGoal {
	private final Mob mob;

	public PetStayGoal(Mob mob) {
		this.mob = mob;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		return Pets.getOrder(mob) == PetOrder.STAY && !mob.isInWater();
	}

	@Override
	public void start() {
		mob.getNavigation().stop();
		mob.setTarget(null);
	}

	@Override
	public void tick() {
		mob.getNavigation().stop();
	}
}
