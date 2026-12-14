package com.cmsj.mixin.tacz;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How many targets a TACZ bullet can go through, for Piercing bolts. Only applied with TACZ. */
@Pseudo
@Mixin(targets = "com.tacz.guns.entity.EntityKineticBullet", remap = false)
public interface TaczBulletAccessor {
	@Accessor(value = "pierce", remap = false)
	int cmsj$getPierce();

	@Accessor(value = "pierce", remap = false)
	void cmsj$setPierce(int pierce);
}
