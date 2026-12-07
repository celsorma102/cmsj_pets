package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractCubeMob.class)
public abstract class AbstractCubeMobMixin {
	/** A pet slime only hurts its target by touch: not other players or iron golems it bumps into. */
	@Inject(method = "dealDamage", at = @At("HEAD"), cancellable = true)
	private void cmsj$onlyHurtTarget(LivingEntity target, CallbackInfo ci) {
		AbstractCubeMob self = (AbstractCubeMob) (Object) this;
		if (Pets.isPet(self) && self.getTarget() != target) {
			ci.cancel();
		}
	}

	/**
	 * A pet slime (or a slime budded off by Split) that really dies doesn't split: the small slimes would be wild and
	 * attack the owner.
	 */
	@Inject(method = "getSplitCount", at = @At("HEAD"), cancellable = true)
	private void cmsj$petsDontSplit(CallbackInfoReturnable<Integer> cir) {
		if (Pets.isPet((AbstractCubeMob) (Object) this)) {
			cir.setReturnValue(0);
		}
	}
}
