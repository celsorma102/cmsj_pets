package com.cmsj.pet.kind;

import com.cmsj.compat.tacz.TaczCompat;
import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.player.Player;

/**
 * Bridge for pets whose vanilla AI is a brain (piglins, hoglins, zoglins): the pet goals still choose the target and
 * follow the owner, and every tick, before the brain thinks, this copies their choice into the brain's memories. The
 * brain keeps its own way of fighting (sword, crossbow, toss) but forgets its grudges, fears and hunts.
 */
public final class PetBrains {
	public static final double FOLLOW_START = 8.0;
	public static final float FOLLOW_SPEED = 1.2F;
	public static final int FOLLOW_CLOSE_ENOUGH = 3;

	private PetBrains() {
	}

	public static void sync(Mob pet) {
		Brain<?> brain = pet.getBrain();
		// No grudges, fears, hunts or victory dances of its own.
		brain.eraseMemory(MemoryModuleType.ANGRY_AT);
		brain.eraseMemory(MemoryModuleType.UNIVERSAL_ANGER);
		brain.eraseMemory(MemoryModuleType.AVOID_TARGET);
		brain.eraseMemory(MemoryModuleType.CELEBRATE_LOCATION);
		brain.eraseMemory(MemoryModuleType.DANCING);
		brain.setMemory(MemoryModuleType.HUNTED_RECENTLY, true);

		// The target the pet goals chose (kept in the mob's own field, which these mobs don't read).
		LivingEntity wanted = ((MobAccessor) pet).cmsj$rawTarget();
		if (wanted != null && (!wanted.isAlive() || Pets.sameTeam(pet, wanted))) {
			pet.setTarget(null);
			wanted = null;
		}
		LivingEntity attacking = brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
		// With a gun, the fight is run by the pet's gun goal: the brain must neither attack nor walk.
		if (wanted != null && TaczCompat.holdsGun(pet)) {
			brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
			brain.eraseMemory(MemoryModuleType.WALK_TARGET);
			return;
		}
		if (wanted != null) {
			if (attacking != wanted) {
				brain.setMemory(MemoryModuleType.ATTACK_TARGET, wanted);
				brain.eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
			}
			return;
		}
		if (attacking != null) {
			brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
		}

		// Out of a fight: stay put, or walk back to the owner instead of strolling around.
		PetOrder order = Pets.getOrder(pet);
		if (order == PetOrder.STAY) {
			brain.eraseMemory(MemoryModuleType.WALK_TARGET);
		} else if (order == PetOrder.FOLLOW) {
			Player owner = Pets.getOwner(pet);
			if (owner != null && owner.level() == pet.level() && owner.distanceToSqr(pet) > FOLLOW_START * FOLLOW_START) {
				brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(owner, FOLLOW_SPEED, FOLLOW_CLOSE_ENOUGH));
			}
		}
	}
}
