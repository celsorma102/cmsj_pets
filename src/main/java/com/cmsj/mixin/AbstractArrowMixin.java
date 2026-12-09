package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Taut string: arrows a pet shoots from a bow knock the target back, like Punch. */
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin {
	/** Vanilla's push per knockback level of an arrow. */
	@Unique
	private static final double PUSH_PER_LEVEL = 0.6;

	@Inject(method = "doKnockback", at = @At("TAIL"))
	private void cmsj$tautString(LivingEntity mob, DamageSource source, CallbackInfo ci) {
		AbstractArrow arrow = (AbstractArrow) (Object) this;
		ItemStack weapon = arrow.getWeaponItem();
		if (!(arrow.getOwner() instanceof Mob pet) || !Pets.isPet(pet) || weapon == null || !weapon.is(Items.BOW)) {
			return;
		}
		float knockback = PetSkills.stat(pet, PetStat.BOW_KNOCKBACK);
		if (knockback <= 0.0F) {
			return;
		}
		double resistance = Math.max(0.0, 1.0 - mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
		Vec3 push = arrow.getDeltaMovement().multiply(1.0, 0.0, 1.0).normalize().scale(knockback * PUSH_PER_LEVEL * resistance);
		if (push.lengthSqr() > 0.0) {
			mob.push(push.x, 0.1, push.z);
		}
	}
}
