package com.cmsj.client.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A mob blocking with a shield (only pets do) holds it up like a player does. */
@Mixin(HumanoidMobRenderer.class)
public abstract class HumanoidMobRendererMixin {
	@Inject(method = "getArmPose(Lnet/minecraft/world/entity/Mob;Lnet/minecraft/world/entity/HumanoidArm;)Lnet/minecraft/client/model/HumanoidModel$ArmPose;",
			at = @At("RETURN"), cancellable = true)
	private void cmsj$blockingPose(Mob mob, HumanoidArm arm, CallbackInfoReturnable<HumanoidModel.ArmPose> cir) {
		if (!mob.isUsingItem() || !mob.getUseItem().has(DataComponents.BLOCKS_ATTACKS)) {
			return;
		}
		HumanoidArm blockingArm = mob.getUsedItemHand() == InteractionHand.MAIN_HAND ? mob.getMainArm() : mob.getMainArm().getOpposite();
		if (arm == blockingArm) {
			cir.setReturnValue(HumanoidModel.ArmPose.BLOCK);
		}
	}
}
