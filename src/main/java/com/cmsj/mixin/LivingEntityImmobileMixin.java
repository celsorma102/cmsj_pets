package com.cmsj.mixin;

import com.cmsj.pet.PetDowned;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityImmobileMixin {
	/** A downed pet doesn't move, jump or run its AI (also synced to clients, so they don't predict movement). */
	@Inject(method = "isImmobile", at = @At("HEAD"), cancellable = true)
	private void cmsj$downedIsImmobile(CallbackInfoReturnable<Boolean> cir) {
		if (PetDowned.isDowned((LivingEntity) (Object) this)) {
			cir.setReturnValue(true);
		}
	}
}
