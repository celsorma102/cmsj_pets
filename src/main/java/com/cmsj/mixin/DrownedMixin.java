package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Drowned;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Wild drowned fight on land only at night or against swimmers; a pet drowned fights whatever its owner fights. */
@Mixin(Drowned.class)
public abstract class DrownedMixin {
	@Inject(method = "okTarget", at = @At("HEAD"), cancellable = true)
	private void cmsj$petsFightAnywhere(@Nullable LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
		if (target != null && Pets.isPet((Drowned) (Object) this)) {
			cir.setReturnValue(true);
		}
	}
}
