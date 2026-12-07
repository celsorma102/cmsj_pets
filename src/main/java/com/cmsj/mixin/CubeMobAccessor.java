package com.cmsj.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractCubeMob.class)
public interface CubeMobAccessor {
	/** The slime's touch attack (vanilla only uses it on players and iron golems). */
	@Invoker("dealDamage")
	void cmsj$dealDamage(LivingEntity target);
}
