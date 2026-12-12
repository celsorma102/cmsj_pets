package com.cmsj.mixin;

import com.cmsj.pet.kind.combat.SnowGolemKind;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import org.spongepowered.asm.mixin.Mixin;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla snowballs only hurt blazes; a pet snow golem's snowballs hurt whatever they hit (its team is spared elsewhere). */
@Mixin(Snowball.class)
public abstract class SnowballMixin {
	@Inject(method = "getDamage", at = @At("RETURN"), cancellable = true)
	private void cmsj$petSnowballDamage(EntityHitResult hitResult, CallbackInfoReturnable<Integer> cir) {
		Snowball self = (Snowball) (Object) this;
		if (SnowGolemKind.isPetSnowball(self)) {
			cir.setReturnValue(Math.max(cir.getReturnValueI(), Math.round(SnowGolemKind.SNOWBALL_DAMAGE)));
		}
	}
}
