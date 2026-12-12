package com.cmsj.client.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.AbstractSkeletonRenderer;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A skeleton loading or aiming a crossbow holds it like a pillager instead of reaching out with both arms. */
@Mixin(AbstractSkeletonRenderer.class)
public abstract class AbstractSkeletonRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/monster/skeleton/AbstractSkeleton;Lnet/minecraft/client/renderer/entity/state/SkeletonRenderState;F)V",
			at = @At("TAIL"))
	private void cmsj$crossbowArms(AbstractSkeleton skeleton, SkeletonRenderState state, float partialTicks, CallbackInfo ci) {
		if (cmsj$crossbowInUse(skeleton)) {
			// Skips the model's zombie-like arms, which it uses for everything but a bow.
			state.isHoldingBow = true;
		}
	}

	@Inject(method = "getArmPose(Lnet/minecraft/world/entity/monster/skeleton/AbstractSkeleton;Lnet/minecraft/world/entity/HumanoidArm;)Lnet/minecraft/client/model/HumanoidModel$ArmPose;",
			at = @At("RETURN"), cancellable = true)
	private void cmsj$crossbowPose(AbstractSkeleton skeleton, HumanoidArm arm, CallbackInfoReturnable<HumanoidModel.ArmPose> cir) {
		if (skeleton.getMainArm() == arm && cmsj$crossbowInUse(skeleton)) {
			cir.setReturnValue(skeleton.isUsingItem() ? HumanoidModel.ArmPose.CROSSBOW_CHARGE : HumanoidModel.ArmPose.CROSSBOW_HOLD);
		}
	}

	/** Loading it, or holding it loaded. Wild skeletons never do either. */
	@Unique
	private static boolean cmsj$crossbowInUse(AbstractSkeleton skeleton) {
		ItemStack hand = skeleton.getMainHandItem();
		return hand.is(Items.CROSSBOW) && (skeleton.isUsingItem() || CrossbowItem.isCharged(hand));
	}
}
