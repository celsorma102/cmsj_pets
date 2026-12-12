package com.cmsj.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ambient.Bat;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Bat.class)
public interface BatAccessor {
	@Accessor("targetPosition")
	void cmsj$setTargetPosition(@Nullable BlockPos targetPosition);
}
