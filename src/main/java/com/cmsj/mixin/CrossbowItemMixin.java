package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A pet's crossbow: Quick draw loads it faster, on top of Quick Charge; Piercing bolts make its arrows go through
 * more enemies, on top of Piercing.
 */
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

	@Inject(method = "createProjectile", at = @At("RETURN"))
	private void cmsj$piercingBolts(Level level, LivingEntity shooter, ItemStack heldItem, ItemStack projectile, boolean isCrit,
									CallbackInfoReturnable<Projectile> cir) {
		if (shooter instanceof Mob pet && Pets.isPet(pet) && cir.getReturnValue() instanceof AbstractArrow arrow) {
			int pierce = Math.round(PetSkills.stat(pet, PetStat.PIERCE));
			if (pierce > 0) {
				((AbstractArrowAccessor) arrow).cmsj$setPierceLevel((byte) Math.min(Byte.MAX_VALUE, arrow.getPierceLevel() + pierce));
			}
		}
	}
}
