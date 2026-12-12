package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * A pet ravager is an aggressive mount: its owner rides and steers it like a horse, and it never breaks leaves. Runs on
 * both sides (the rider's client moves it; pet data is synced).
 */
@Mixin(Ravager.class)
public abstract class RavagerMixin extends Monster {
	protected RavagerMixin(EntityType<? extends Monster> type, Level level) {
		super(type, level);
	}

	private @Nullable Player cmsj$rider() {
		return Pets.isPet(this) && getFirstPassenger() instanceof Player player && Pets.isOwnedBy(this, player) ? player : null;
	}

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		Player rider = cmsj$rider();
		return rider != null ? rider : super.getControllingPassenger();
	}

	@Override
	protected void tickRidden(Player controller, Vec3 riddenInput) {
		super.tickRidden(controller, riddenInput);
		if (cmsj$rider() == controller) {
			setRot(controller.getYRot(), controller.getXRot() * 0.5F);
			yRotO = getYRot();
			yBodyRot = getYRot();
			yHeadRot = getYRot();
		}
	}

	@Override
	protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
		if (cmsj$rider() != controller) {
			return super.getRiddenInput(controller, selfInput);
		}
		float forward = controller.zza <= 0.0F ? controller.zza * 0.25F : controller.zza;
		return new Vec3(controller.xxa * 0.5F, 0.0, forward);
	}

	@Override
	protected float getRiddenSpeed(Player controller) {
		return cmsj$rider() == controller ? (float) getAttributeValue(Attributes.MOVEMENT_SPEED) : super.getRiddenSpeed(controller);
	}

	@Redirect(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z"))
	private boolean cmsj$keepLeaves(ServerLevel level, BlockPos pos, boolean drop, Entity breaker) {
		return !Pets.isPet(this) && level.destroyBlock(pos, drop, breaker);
	}
}
