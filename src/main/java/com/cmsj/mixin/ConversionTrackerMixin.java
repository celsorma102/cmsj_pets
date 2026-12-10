package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import net.minecraft.world.entity.ConversionTracker;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A pet never turns into another mob (zombie or husk drowning, skeleton freezing into a stray): the conversion makes
 * a new, wild mob and the owner loses the pet.
 */
@Mixin(ConversionTracker.class)
public abstract class ConversionTrackerMixin {
	@Shadow
	@Final
	private Mob mob;

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void cmsj$petsDontConvert(CallbackInfo ci) {
		if (Pets.isPet(mob)) {
			ci.cancel();
		}
	}
}
