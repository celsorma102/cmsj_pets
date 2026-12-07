package com.cmsj.mixin;

import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.PetHunger;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetCompanions;
import com.cmsj.pet.kind.PetFighters;
import com.cmsj.pet.kind.PetGuardians;
import com.cmsj.pet.kind.PetKinds;
import com.cmsj.pet.kind.PetMounts;
import com.cmsj.pet.kind.PetPassives;
import com.cmsj.pet.kind.SlimeSplit;
import com.cmsj.pet.skill.PetAbilities;
import com.cmsj.pet.skill.PetUniques;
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
		if (!mob.level().isClientSide() && PetMinions.isMinion(mob)) {
			PetMinions.tick(mob);
		}
		if (!mob.level().isClientSide() && Pets.isPet(mob)) {
			if (SlimeSplit.isSplit(mob)) {
				SlimeSplit.tick(mob);
				return;
			}
			if (PetDowned.isDowned(mob)) {
				PetDowned.tick(mob);
				return;
			}
			PetHunger.tick(mob);
			PetAbilities.tick(mob);
			PetKinds.tick(mob);
			PetUniques.tick(mob);
			PetFighters.tick(mob);
			PetGuardians.tick(mob);
			if (PetCategory.isPassive(mob)) {
				PetPassives.tick(mob);
				PetCompanions.tick(mob);
			} else if (PetCategory.isMount(mob)) {
				PetMounts.tick(mob);
			}
		}
	}
}
