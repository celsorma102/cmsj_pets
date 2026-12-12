package com.cmsj.client.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.zombie.ZombieModel;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zombies reach out with both arms; one blocking with a shield keeps that arm up, as {@link HumanoidModel} poses it. */
@Mixin(ZombieModel.class)
public abstract class ZombieModelMixin {
	/** HumanoidModel's blocking arm: tilt, and the head turns it within these limits. */
	@Unique
	private static final float BLOCK_TILT = 0.9424779F;
	@Unique
	private static final float BLOCK_TURN = 30.0F * Mth.DEG_TO_RAD;

	@Inject(method = "setupAttackAnimation(Lnet/minecraft/client/renderer/entity/state/ZombieRenderState;)V", at = @At("TAIL"))
	private void cmsj$keepShieldUp(ZombieRenderState state, CallbackInfo ci) {
		HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
		if (state.rightArmPose == HumanoidModel.ArmPose.BLOCK) {
			cmsj$pose(model, model.rightArm, true);
		}
		if (state.leftArmPose == HumanoidModel.ArmPose.BLOCK) {
			cmsj$pose(model, model.leftArm, false);
		}
	}

	@Unique
	private static void cmsj$pose(HumanoidModel<?> model, ModelPart arm, boolean right) {
		arm.xRot = -BLOCK_TILT + Math.clamp(model.head.xRot, -Mth.PI * 4.0F / 9.0F, 0.43633232F);
		arm.yRot = (right ? -BLOCK_TURN : BLOCK_TURN) + Math.clamp(model.head.yRot, -Mth.PI / 6.0F, Mth.PI / 6.0F);
		arm.zRot = 0.0F;
	}
}
