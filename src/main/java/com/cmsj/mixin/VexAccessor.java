package com.cmsj.mixin;

import net.minecraft.world.entity.monster.Vex;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Vex.class)
public interface VexAccessor {
	@Accessor("hasLimitedLife")
	void cmsj$setHasLimitedLife(boolean hasLimitedLife);
}
