package com.cmsj.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Creeper.class)
public interface CreeperAccessor {
	@Accessor("maxSwell")
	void cmsj$setMaxSwell(int maxSwell);

	@Accessor("DATA_IS_POWERED")
	static EntityDataAccessor<Boolean> cmsj$poweredData() {
		throw new AssertionError();
	}

	@Invoker("explodeCreeper")
	void cmsj$explode();
}
