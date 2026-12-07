package com.cmsj.pet.goal;

import com.cmsj.pet.Pets;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/** Targets whatever the owner attacked. */
public class PetOwnerHurtTargetGoal extends TargetGoal implements PetGoal {
	private @Nullable LivingEntity ownerTarget;
	private int timestamp;

	public PetOwnerHurtTargetGoal(Mob mob) {
		super(mob, false);
		this.setFlags(EnumSet.of(Goal.Flag.TARGET));
	}

	@Override
	public boolean canUse() {
		if (!Pets.mayFight(mob)) {
			return false;
		}
		Player owner = Pets.getOwner(mob);
		if (owner == null) {
			return false;
		}
		ownerTarget = owner.getLastHurtMob();
		return owner.getLastHurtMobTimestamp() != timestamp
				&& ownerTarget != null
				&& !Pets.sameTeam(mob, ownerTarget)
				&& canAttack(ownerTarget, TargetingConditions.DEFAULT);
	}

	@Override
	public void start() {
		mob.setTarget(ownerTarget);
		Player owner = Pets.getOwner(mob);
		if (owner != null) {
			timestamp = owner.getLastHurtMobTimestamp();
		}
		super.start();
	}
}
