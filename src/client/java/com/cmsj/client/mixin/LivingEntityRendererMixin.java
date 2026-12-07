package com.cmsj.client.mixin;

import com.cmsj.pet.PetDowned;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	/** A downed pet lies on its side, like the vanilla death animation frozen at the end, without the red tint. */
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
			at = @At("TAIL"))
	private void cmsj$lieDownWhenDowned(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo ci) {
		if (PetDowned.isDowned(entity) && entity.isAlive()) {
			state.deathTime = 20.0F;
			state.hasRedOverlay = entity.hurtTime > 0;
			state.walkAnimationSpeed = 0.0F;
		}
	}
}
