package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import net.minecraft.world.entity.PathfinderMob;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A pet drowned stays with its owner by day instead of heading for the nearest water. */
@Mixin(targets = "net.minecraft.world.entity.monster.zombie.Drowned$DrownedGoToWaterGoal")
public abstract class DrownedGoToWaterGoalMixin {
	@Shadow
	@Final
	private PathfinderMob mob;

	@Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
	private void cmsj$petsStayAshore(CallbackInfoReturnable<Boolean> cir) {
		if (Pets.isPet(mob)) {
			cir.setReturnValue(false);
		}
	}
}
