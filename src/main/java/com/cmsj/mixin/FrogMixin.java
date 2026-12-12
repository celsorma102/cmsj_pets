package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.frog.Frog;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Frog.class)
public abstract class FrogMixin {
	/** Frogs eat small slimes and magma cubes, but not the ones that are somebody's pet (the sensor and the tongue both ask). */
	@Inject(method = "canEat", at = @At("HEAD"), cancellable = true)
	private static void cmsj$notPets(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
		if (Pets.isPet(entity)) {
			cir.setReturnValue(false);
		}
	}
}
