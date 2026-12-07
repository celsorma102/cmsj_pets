package com.cmsj.mixin;

import com.cmsj.pet.PetDowned;
import com.cmsj.pet.PetHunger;
import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetAbilities;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public abstract class MobAiStepMixin {
	/** Server-side per-tick pet logic. */
	@Inject(method = "aiStep", at = @At("HEAD"))
	private void cmsj$petTick(CallbackInfo ci) {
		Mob mob = (Mob) (Object) this;
		if (!mob.level().isClientSide() && com.cmsj.pet.PetMinions.isMinion(mob)) {
			com.cmsj.pet.PetMinions.tick(mob);
		}
		if (!mob.level().isClientSide() && Pets.isPet(mob)) {
			if (com.cmsj.pet.kind.SlimeSplit.isSplit(mob)) {
				com.cmsj.pet.kind.SlimeSplit.tick(mob);
				return;
			}
			if (PetDowned.isDowned(mob)) {
				PetDowned.tick(mob);
				return;
			}
			PetHunger.tick(mob);
			PetAbilities.tick(mob);
			com.cmsj.pet.kind.PetKinds.tick(mob);
			com.cmsj.pet.skill.PetUniques.tick(mob);
			com.cmsj.pet.kind.PetFighters.tick(mob);
			com.cmsj.pet.kind.PetGuardians.tick(mob);
			if (com.cmsj.pet.PetCategory.isPassive(mob)) {
				com.cmsj.pet.kind.PetPassives.tick(mob);
				com.cmsj.pet.kind.PetCompanions.tick(mob);
			} else if (com.cmsj.pet.PetCategory.isMount(mob)) {
				com.cmsj.pet.kind.PetMounts.tick(mob);
			}
		}
	}
}
