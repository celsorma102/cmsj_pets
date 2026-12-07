package com.cmsj.mixin;

import com.cmsj.pet.kind.combat.SnowGolemKind;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Vanilla snowballs only hurt blazes; a pet snow golem's snowballs hurt whatever they hit (its team is spared elsewhere). */
@Mixin(Snowball.class)
public abstract class SnowballMixin {
	@ModifyArg(method = "onHitEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)V"), index = 1)
	private float cmsj$petSnowballDamage(float damage) {
		Snowball self = (Snowball) (Object) this;
		return SnowGolemKind.isPetSnowball(self) ? Math.max(damage, SnowGolemKind.SNOWBALL_DAMAGE) : damage;
	}
}
