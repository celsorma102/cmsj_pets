package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Armadillo.class)
public abstract class ArmadilloMixin {
	/** A pet armadillo doesn't roll up when its owner (or the owner's pets) runs past. */
	@Inject(method = "isScaredBy", at = @At("HEAD"), cancellable = true)
	private void cmsj$notScaredOfTeam(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
		Armadillo self = (Armadillo) (Object) this;
		if (Pets.isPet(self) && Pets.sameTeam(self, entity)) {
			cir.setReturnValue(false);
		}
	}
}
