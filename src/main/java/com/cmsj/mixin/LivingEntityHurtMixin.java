package com.cmsj.mixin;

import com.cmsj.pet.skill.PetAbilities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * Every hit goes through the pet skills: damage bonuses of a pet attacker, resistances of a pet victim, and what a
 * pet's shield sends back.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityHurtMixin {
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float cmsj$petDamage(float damage, ServerLevel level, DamageSource source) {
		return PetAbilities.modifyDamage((LivingEntity) (Object) this, level, source, damage);
	}

	@Inject(method = "applyItemBlocking", at = @At("RETURN"))
	private void cmsj$shieldCounter(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Optional<Float>> cir) {
		cir.getReturnValue().ifPresent(blocked -> PetAbilities.shieldCounter((LivingEntity) (Object) this, level, source, blocked));
	}
}
