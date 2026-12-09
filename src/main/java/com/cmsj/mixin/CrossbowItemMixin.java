package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Quick draw also loads a pet's crossbow faster, on top of Quick Charge. */
@Mixin(CrossbowItem.class)
public abstract class CrossbowItemMixin {
	/** Same cap as for the bow. */
	@Unique
	private static final float MAX_FASTER = 0.6F;

	@Inject(method = "getChargeDuration", at = @At("RETURN"), cancellable = true)
	private static void cmsj$petQuickDraw(ItemStack crossbow, LivingEntity user, CallbackInfoReturnable<Integer> cir) {
		if (user instanceof Mob pet && Pets.isPet(pet)) {
			float faster = Math.min(MAX_FASTER, PetSkills.stat(pet, PetStat.DRAW_SPEED));
			if (faster > 0.0F) {
				cir.setReturnValue(Math.max(1, Math.round(cir.getReturnValueI() * (1.0F - faster))));
			}
		}
	}
}
