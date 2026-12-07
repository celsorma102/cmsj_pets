package com.cmsj.pet.goal;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.Pets;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;

/**
 * Wild monsters hunt sustenance pets, like they hunt villagers. Neutral monsters (endermen, piglins…) don't,
 * and creepers would only blow the farm up. Added to every wild monster when it loads.
 */
public class HuntPassivePetGoal extends NearestAttackableTargetGoal<Mob> {
	public HuntPassivePetGoal(Monster monster) {
		super(monster, Mob.class, 10, true, false,
				(target, level) -> Pets.isPet(target) && PetCategory.isPassive(target) && !PetDowned.isDowned(target));
	}

	public static void addTo(Monster monster) {
		if (!(monster instanceof NeutralMob) && !(monster instanceof Creeper)) {
			((MobAccessor) monster).cmsj$getTargetSelector().addGoal(3, new HuntPassivePetGoal(monster));
		}
	}

	@Override
	public boolean canUse() {
		// A monster that became a pet (or a minion) since the goal was added stops hunting.
		return !Pets.isPet(mob) && super.canUse();
	}

	@Override
	public boolean canContinueToUse() {
		return !Pets.isPet(mob) && super.canContinueToUse();
	}
}
