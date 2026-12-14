package com.cmsj.mixin;

import com.cmsj.compat.tacz.TaczBonus;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Pet skeletons aim better. The second float of doBulletSpread is the inaccuracy. Only applied with TACZ. */
@Pseudo
@Mixin(targets = "com.tacz.guns.item.ModernKineticGunItem", remap = false)
public abstract class TaczSpreadMixin {
	@ModifyVariable(method = "doBulletSpread", at = @At("HEAD"), argsOnly = true, ordinal = 1, remap = false)
	private float cmsj$steadyAim(float inaccuracy, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) LivingEntity shooter) {
		return inaccuracy * TaczBonus.spread(shooter);
	}
}
