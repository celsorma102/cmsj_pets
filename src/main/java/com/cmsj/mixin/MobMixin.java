package com.cmsj.mixin;

import com.cmsj.pet.PetConfig;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.Pets;
import com.cmsj.pet.Truce;
import com.cmsj.pet.kind.combat.SlimeSplit;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
public abstract class MobMixin {
	/** Pets don't burn in daylight (the only vanilla weakness the mod removes). */
	@Inject(method = "isSunBurnTick", at = @At("HEAD"), cancellable = true)
	private void cmsj$noSunBurnForPets(CallbackInfoReturnable<Boolean> cir) {
		if (Pets.isPet((Mob) (Object) this)) {
			cir.setReturnValue(false);
		}
	}

	/**
	 * A pet never targets its owner or the owner's other pets; a just-released mob spares its former owner for a while;
	 * nobody targets a downed pet.
	 */
	@Inject(method = "canAttack", at = @At("HEAD"), cancellable = true)
	private void cmsj$neverAttackTeam(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
		Mob self = (Mob) (Object) this;
		if (Pets.sameTeam(self, target) || PetConfig.pvpBlocked(self, target) || Truce.protects(self, target) || PetDowned.isDowned(target)
				|| SlimeSplit.isSplit(target)) {
			cir.setReturnValue(false);
		}
	}

	/** Pets never despawn, not even in peaceful difficulty. */
	@Inject(method = "checkDespawn", at = @At("HEAD"), cancellable = true)
	private void cmsj$petsNeverDespawn(CallbackInfo ci) {
		if (Pets.isPet((Mob) (Object) this)) {
			ci.cancel();
		}
	}
}
