package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.world.entity.monster.Enderman;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Enderman.class)
public abstract class EndermanMixin {
	/** Rain ward: a pet enderman with it is no longer hurt by water and rain. */
	@Inject(method = "isSensitiveToWater", at = @At("HEAD"), cancellable = true)
	private void cmsj$rainWard(CallbackInfoReturnable<Boolean> cir) {
		Enderman self = (Enderman) (Object) this;
		if (!self.level().isClientSide() && Pets.isPet(self) && PetSkills.stat(self, PetStat.RAIN_WARD) > 0.0F) {
			cir.setReturnValue(false);
		}
	}
}
