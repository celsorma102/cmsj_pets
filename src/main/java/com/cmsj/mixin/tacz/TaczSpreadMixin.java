package com.cmsj.mixin.tacz;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.Mob;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.Pets;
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
	/** Piercing bolts: a pet's bullets go through more enemies. */
	@Inject(method = "doBulletSpread", at = @At("HEAD"), require = 0, remap = false)
	private void cmsj$piercing(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) LivingEntity shooter,
			@com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Projectile projectile) {
		if (shooter instanceof Mob pet && Pets.isPet(pet) && projectile instanceof TaczBulletAccessor bullet) {
			bullet.cmsj$setPierce(bullet.cmsj$getPierce() + Math.round(PetSkills.stat(pet, PetStat.PIERCE)));
		}
	}

	@ModifyVariable(method = "doBulletSpread", at = @At("HEAD"), argsOnly = true, ordinal = 1, remap = false, require = 0)
	private float cmsj$steadyAim(float inaccuracy, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) LivingEntity shooter) {
		return inaccuracy * TaczBonus.spread(shooter);
	}
}
