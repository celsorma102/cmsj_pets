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

/** Targets whoever hurt the owner. */
public class PetOwnerHurtByTargetGoal extends TargetGoal implements PetGoal {
	private @Nullable LivingEntity attacker;
	private int timestamp;

	public PetOwnerHurtByTargetGoal(Mob mob) {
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
		attacker = owner.getLastHurtByMob();
		return owner.getLastHurtByMobTimestamp() != timestamp
				&& attacker != null
				&& !Pets.sameTeam(mob, attacker)
				&& canAttack(attacker, TargetingConditions.DEFAULT);
	}

	@Override
	public void start() {
		mob.setTarget(attacker);
		Player owner = Pets.getOwner(mob);
		if (owner != null) {
			timestamp = owner.getLastHurtByMobTimestamp();
		}
		super.start();
	}
}
