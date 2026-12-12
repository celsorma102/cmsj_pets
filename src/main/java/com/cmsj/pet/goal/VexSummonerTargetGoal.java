package com.cmsj.pet.goal;

import com.cmsj.pet.PetHelpers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Vex;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * A summoned vex attacks what its evoker is fighting, for as long as the evoker has a target: the vanilla goal that does
 * this is removed with the other target goals, and the vex would otherwise stop at the mob it was summoned against.
 */
public class VexSummonerTargetGoal extends Goal implements PetGoal {
	private final Vex vex;

	public VexSummonerTargetGoal(Vex vex) {
		this.vex = vex;
		this.setFlags(EnumSet.of(Goal.Flag.TARGET));
	}

	private @Nullable LivingEntity summonerTarget() {
		if (vex.getOwner() instanceof Mob summoner && summoner.isAlive()) {
			LivingEntity target = PetHelpers.fightTarget(summoner);
			return target != null && target != vex.getTarget() && vex.canAttack(target) ? target : null;
		}
		return null;
	}

	@Override
	public boolean canUse() {
		return summonerTarget() != null;
	}

	@Override
	public void start() {
		vex.setTarget(summonerTarget());
	}

	@Override
	public boolean canContinueToUse() {
		return false;
	}
}
