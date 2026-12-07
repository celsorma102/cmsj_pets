package com.cmsj.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Slimes move by jumping where they face: their move control ignores paths, so a pet slime is steered with these. */
@Mixin(targets = "net.minecraft.world.entity.monster.cubemob.AbstractCubeMob$CubeMobMoveControl")
public interface CubeMobMoveControlAccessor {
	@Invoker("setDirection")
	void cmsj$setDirection(float yRot, boolean aggressive);

	@Invoker("setWantedMovement")
	void cmsj$setWantedMovement(double speedModifier);
}
