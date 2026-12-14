package com.cmsj.mixin.tacz;

import com.cmsj.compat.tacz.TaczCompat;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pet skeletons never spend ammunition. Only applied when TACZ is installed. */
@Pseudo
@Mixin(targets = "com.tacz.guns.entity.shooter.LivingEntityAmmoCheck", remap = false)
public abstract class TaczAmmoCheckMixin {
	@Shadow
	@Final
	private LivingEntity shooter;

	@Inject(method = "needCheckAmmo", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
	private void cmsj$freeAmmo(CallbackInfoReturnable<Boolean> cir) {
		if (TaczCompat.freeAmmo(shooter)) {
			cir.setReturnValue(false);
		}
	}
}
