package com.cmsj.pet.goal;

import com.cmsj.pet.Pets;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;

/** Vanilla retaliation, switched off while the pet is passive or ordered to stay. */
public class PetHurtByTargetGoal extends HurtByTargetGoal implements PetGoal {
	public PetHurtByTargetGoal(PathfinderMob mob) {
		super(mob);
	}

	@Override
	public boolean canUse() {
		return Pets.mayFight(mob) && super.canUse();
	}

	@Override
	public boolean canContinueToUse() {
		return Pets.mayFight(mob) && super.canContinueToUse();
	}
}
