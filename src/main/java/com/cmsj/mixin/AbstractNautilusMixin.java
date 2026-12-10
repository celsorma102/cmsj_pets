package com.cmsj.mixin;

import com.cmsj.pet.kind.mount.NautilusKind;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Deep dash: a pet nautilus dashes farther and recharges sooner, on both sides (the rider's client gates the jump). */
@Mixin(AbstractNautilus.class)
public abstract class AbstractNautilusMixin {
	@Shadow
	private int dashCooldown;

	@Shadow
	@Final
	private static EntityDataAccessor<Boolean> DASH;

	@ModifyArg(method = "executeRidersJump", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/nautilus/AbstractNautilus;addDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
	private Vec3 cmsj$fartherDash(Vec3 dash) {
		return NautilusKind.deepDash((AbstractNautilus) (Object) this) ? dash.scale(NautilusKind.DEEP_DASH_BONUS) : dash;
	}

	@Inject(method = "executeRidersJump", at = @At("TAIL"))
	private void cmsj$quickerDash(CallbackInfo ci) {
		shorten();
	}

	@Inject(method = "onSyncedDataUpdated", at = @At("TAIL"))
	private void cmsj$quickerDashSynced(EntityDataAccessor<?> accessor, CallbackInfo ci) {
		if (DASH.equals(accessor)) {
			shorten();
		}
	}

	private void shorten() {
		if (dashCooldown > NautilusKind.DEEP_DASH_COOLDOWN && NautilusKind.deepDash((AbstractNautilus) (Object) this)) {
			dashCooldown = NautilusKind.DEEP_DASH_COOLDOWN;
		}
	}
}
