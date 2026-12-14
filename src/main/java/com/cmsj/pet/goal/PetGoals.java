package com.cmsj.pet.goal;

import com.cmsj.compat.tacz.TaczCompat;
import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.kind.PetKinds;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;

/**
 * Swaps who a mob targets without touching how it attacks.
 * The mob's own attack goals (bow, swell, melee…) stay; its target goals are replaced by owner goals.
 */
public final class PetGoals {
	private PetGoals() {
	}

	public static void apply(Mob mob) {
		MobAccessor accessor = (MobAccessor) mob;
		GoalSelector goals = accessor.cmsj$getGoalSelector();
		GoalSelector targets = accessor.cmsj$getTargetSelector();

		// Pets don't burn in the sun, so the sun-avoiding goals only get in the way.
		goals.removeAllGoals(goal -> goal instanceof PetGoal || goal instanceof RestrictSunGoal || goal instanceof FleeSunGoal);
		// Every vanilla target goal (attack nearest player, iron golem, turtle…) goes.
		targets.removeAllGoals(goal -> true);

		goals.addGoal(0, new PetStayGoal(mob));
		goals.addGoal(3, new PetFollowOwnerGoal(mob, 1.2, 10.0F, 3.0F));

		if (!PetCategory.fights(mob)) {
			// Sustenance pets and mounts never pick fights: no target goals. Their vanilla panic makes them run when hit.
			goals.removeAllGoals(goal -> goal instanceof BreedGoal);
			// Sustenance pets run from whatever is hunting them; mounts stay under their rider's control.
			if (PetCategory.isPassive(mob) && mob instanceof PathfinderMob pathfinder) {
				goals.addGoal(-1, new PetFleeGoal(pathfinder));
			}
			PetKinds.prepare(mob);
			return;
		}
		goals.addGoal(1, new PetShieldGoal(mob));
		TaczCompat.addGoal(mob, goals);
		targets.addGoal(1, new PetOwnerHurtByTargetGoal(mob));
		targets.addGoal(2, new PetOwnerHurtTargetGoal(mob));
		if (mob instanceof PathfinderMob pathfinder) {
			targets.addGoal(3, new PetHurtByTargetGoal(pathfinder));
		}
		targets.addGoal(4, new PetAggressiveTargetGoal(mob));
		PetKinds.prepare(mob);
	}
}
