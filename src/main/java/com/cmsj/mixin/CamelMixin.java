package com.cmsj.mixin;

import com.cmsj.pet.kind.mount.CamelHuskKind;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Dune dash: a pet camel husk dashes farther from sand. Runs on the side that moves the camel (its rider's client). */
@Mixin(Camel.class)
public abstract class CamelMixin {
	@ModifyArg(method = "executeRidersJump", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/camel/Camel;addDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
	private Vec3 cmsj$duneDash(Vec3 dash) {
		float bonus = CamelHuskKind.dashBonus((Camel) (Object) this);
		return bonus == 1.0F ? dash : dash.multiply(bonus, 1.0, bonus);
	}
}
