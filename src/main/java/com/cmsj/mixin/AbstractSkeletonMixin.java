package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pet skeletons: the same aim and draw time on every difficulty (vanilla normal), Quick draw, and Volley.
 */
@Mixin(AbstractSkeleton.class)
public abstract class AbstractSkeletonMixin extends Monster {
	/** Vanilla normal-difficulty values. */
	@Unique
	private static final int PET_DRAW_TICKS = 40;
	@Unique
	private static final float PET_UNCERTAINTY = 6.0F;
	@Unique
	private static final int VOLLEY_EVERY = 3;
	@Unique
	private static final int VOLLEY_EXTRA_ARROWS = 2;

	@Shadow
	@Final
	private RangedBowAttackGoal<AbstractSkeleton> bowGoal;

	@Unique
	private int cmsj$shots;
	@Unique
	private boolean cmsj$volleying;

	protected AbstractSkeletonMixin(EntityType<? extends Monster> type, Level level) {
		super(type, level);
	}

	@Shadow
	public abstract void performRangedAttack(LivingEntity target, float power);

	@Inject(method = "reassessWeaponGoal", at = @At("TAIL"))
	private void cmsj$petDrawSpeed(CallbackInfo ci) {
		if (Pets.isPet(this)) {
			float faster = Math.min(0.6F, PetSkills.stat(this, PetStat.DRAW_SPEED));
			bowGoal.setMinAttackInterval(Math.round(PET_DRAW_TICKS * (1.0F - faster)));
		}
	}

	@Inject(method = "performRangedAttack", at = @At("TAIL"))
	private void cmsj$volley(LivingEntity target, float power, CallbackInfo ci) {
		if (cmsj$volleying || !Pets.isPet(this) || PetSkills.stat(this, PetStat.VOLLEY) <= 0.0F) {
			return;
		}
		if (++cmsj$shots % VOLLEY_EVERY == 0) {
			cmsj$volleying = true;
			try {
				for (int i = 0; i < VOLLEY_EXTRA_ARROWS; i++) {
					performRangedAttack(target, power);
				}
			} finally {
				cmsj$volleying = false;
			}
		}
	}

	/** Overrides RangedAttackMob's default: pets aim like on normal difficulty, whatever the world's difficulty. */
	public float rangedAttackUncertainty(Level level) {
		return Pets.isPet(this) ? PET_UNCERTAINTY : 14 - level.getDifficulty().getId() * 4;
	}
}
