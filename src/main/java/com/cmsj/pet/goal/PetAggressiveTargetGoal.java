package com.cmsj.pet.goal;

import com.cmsj.pet.PetStance;
import com.cmsj.pet.Pets;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;

/**
 * Aggressive stance: hunts nearby hostile mobs that aren't pets.
 * Leaves creepers alone, like a vanilla wolf, so the pet doesn't set them off next to its owner.
 */
public class PetAggressiveTargetGoal extends NearestAttackableTargetGoal<LivingEntity> implements PetGoal {
	public PetAggressiveTargetGoal(Mob mob) {
		super(mob, LivingEntity.class, 10, true, false,
				(target, level) -> target instanceof Enemy && !(target instanceof Creeper) && !Pets.isPet(target));
	}

	@Override
	public boolean canUse() {
		return Pets.mayFight(mob) && Pets.getStance(mob) == PetStance.AGGRESSIVE && super.canUse();
	}

	@Override
	public boolean canContinueToUse() {
		return Pets.mayFight(mob) && super.canContinueToUse();
	}
}
