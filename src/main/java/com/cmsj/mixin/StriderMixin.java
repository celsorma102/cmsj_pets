package com.cmsj.mixin;

import com.cmsj.pet.kind.mount.StriderKind;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pet striders: steered by hand with Lava walker, never cold with Thermal skin. Runs on both sides (pet data is synced). */
@Mixin(Strider.class)
public abstract class StriderMixin {
	@Inject(method = "getControllingPassenger", at = @At("RETURN"), cancellable = true)
	private void cmsj$steerByHand(CallbackInfoReturnable<LivingEntity> cir) {
		Strider self = (Strider) (Object) this;
		if (cir.getReturnValue() == null && self.isSaddled() && self.getFirstPassenger() instanceof Player rider
				&& StriderKind.steeredByHand(self, rider)) {
			cir.setReturnValue(rider);
		}
	}

	@ModifyVariable(method = "setSuffocating", at = @At("HEAD"), argsOnly = true)
	private boolean cmsj$neverCold(boolean flag) {
		return flag && !StriderKind.neverCold((Strider) (Object) this);
	}
}
