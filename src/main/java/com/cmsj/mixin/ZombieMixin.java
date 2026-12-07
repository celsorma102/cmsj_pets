package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import net.minecraft.world.entity.monster.zombie.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Zombie.class)
public abstract class ZombieMixin {
	/** A pet zombie stays a zombie underwater (the conversion would make a new mob and lose the pet). */
	@Inject(method = "convertsInWater", at = @At("HEAD"), cancellable = true)
	private void cmsj$petsDontDrown(CallbackInfoReturnable<Boolean> cir) {
		if (Pets.isPet((Zombie) (Object) this)) {
			cir.setReturnValue(false);
		}
	}
}
