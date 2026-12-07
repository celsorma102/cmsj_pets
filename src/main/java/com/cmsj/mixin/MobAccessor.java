package com.cmsj.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Mob.class)
public interface MobAccessor {
	@Accessor("goalSelector")
	GoalSelector cmsj$getGoalSelector();

	@Accessor("targetSelector")
	GoalSelector cmsj$getTargetSelector();

	/** The target chosen by the target goals, even for brain mobs whose getTarget() reads the brain. */
	@Accessor("target")
	@Nullable LivingEntity cmsj$rawTarget();
}
