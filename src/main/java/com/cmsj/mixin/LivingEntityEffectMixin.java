package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.sustenance.RabbitKind;
import com.cmsj.pet.kind.PetKindEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityEffectMixin {
	@Shadow
	protected abstract void dropFromLootTable(ServerLevel level, DamageSource source, boolean playerKilled);

	/** Harmful effects from a pet (a witch's splash potions…) never land on its owner's side. */
	@Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
			at = @At("HEAD"), cancellable = true)
	private void cmsj$noHarmfulEffectsOnTeam(MobEffectInstance effect, @Nullable Entity source, CallbackInfoReturnable<Boolean> cir) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (source != null && source != self && !effect.getEffect().value().isBeneficial() && Pets.isPet(source) && Pets.sameTeam(source, self)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("RETURN"))
	private void cmsj$afterEffect(MobEffectInstance effect, @Nullable Entity source, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ()) {
			PetKindEvents.afterEffect((LivingEntity) (Object) this, effect, source);
		}
	}

	/** Resilient pets shrug off some effects. */
	@Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
	private void cmsj$resilient(MobEffectInstance effect, CallbackInfoReturnable<Boolean> cir) {
		if (PetKindEvents.resists((LivingEntity) (Object) this, effect)) {
			cir.setReturnValue(false);
		}
	}

	/** Plunder: a victim of a pet fox drops its loot a second time. */
	@Inject(method = "dropAllDeathLoot", at = @At("TAIL"))
	private void cmsj$plunder(ServerLevel level, DamageSource source, CallbackInfo ci) {
		if (PetKindEvents.doublesLoot(source, (LivingEntity) (Object) this) || RabbitKind.luckyLoot(source, (LivingEntity) (Object) this)) {
			dropFromLootTable(level, source, true);
		}
	}
}
