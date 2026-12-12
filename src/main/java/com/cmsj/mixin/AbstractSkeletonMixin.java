package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pet skeletons: the same aim and draw time on every difficulty (vanilla normal), Quick draw, and Volley.
 * A pet skeleton also uses a crossbow like a pillager does, with its enchantments (Multishot, Piercing, Quick Charge)
 * and fireworks held in the off hand.
 */
@Mixin(AbstractSkeleton.class)
public abstract class AbstractSkeletonMixin extends Monster implements CrossbowAttackMob {
	/** Vanilla normal-difficulty values. */
	@Unique
	private static final int PET_DRAW_TICKS = 40;
	@Unique
	private static final float PET_UNCERTAINTY = 6.0F;
	@Unique
	private static final int VOLLEY_EVERY = 3;
	@Unique
	private static final int VOLLEY_EXTRA_ARROWS = 2;
	/** Same as a pillager's. */
	@Unique
	private static final float CROSSBOW_POWER = 1.6F;
	/** Same range as the skeleton's bow. */
	@Unique
	private static final float CROSSBOW_RANGE = 15.0F;
	@Unique
	private static final int ATTACK_PRIORITY = 4;

	@Shadow
	@Final
	private RangedBowAttackGoal<AbstractSkeleton> bowGoal;
	@Shadow
	@Final
	private MeleeAttackGoal meleeGoal;

	@Unique
	private @Nullable RangedCrossbowAttackGoal<?> cmsj$crossbowGoal;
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
	private void cmsj$petWeapons(CallbackInfo ci) {
		if (level() == null || level().isClientSide()) {
			return;
		}
		if (cmsj$crossbowGoal != null) {
			goalSelector.removeGoal(cmsj$crossbowGoal);
		}
		if (!Pets.isPet(this)) {
			return;
		}
		float faster = Math.min(0.6F, PetSkills.stat(this, PetStat.DRAW_SPEED));
		bowGoal.setMinAttackInterval(Math.round(PET_DRAW_TICKS * (1.0F - faster)));
		if (cmsj$usesCrossbow()) {
			goalSelector.removeGoal(meleeGoal);
			goalSelector.addGoal(ATTACK_PRIORITY, cmsj$crossbowGoal());
		}
	}

	/** Crossbow shots go through the crossbow, which knows its enchantments; Volley adds plain arrows. */
	@Inject(method = "performRangedAttack", at = @At("HEAD"), cancellable = true)
	private void cmsj$crossbowShot(LivingEntity target, float power, CallbackInfo ci) {
		if (cmsj$volleying || !cmsj$usesCrossbow()) {
			return;
		}
		performCrossbowAttack(this, CROSSBOW_POWER);
		cmsj$volley(target, power, ci);
		ci.cancel();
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

	@Override
	public void setChargingCrossbow(boolean isCharging) {
		// The client sees the charge through the item in use; nothing to sync.
	}

	@Override
	public void onCrossbowAttackPerformed() {
		noActionTime = 0;
	}

	/** A pet holding a crossbow and no bow. */
	@Unique
	private boolean cmsj$usesCrossbow() {
		return Pets.isPet(this) && isHolding(Items.CROSSBOW) && !isHolding(Items.BOW);
	}

	@Unique
	@SuppressWarnings({"rawtypes", "unchecked"})
	private RangedCrossbowAttackGoal<?> cmsj$crossbowGoal() {
		if (cmsj$crossbowGoal == null) {
			// The goal wants a Monster that is also a CrossbowAttackMob, which this mixin makes every skeleton.
			cmsj$crossbowGoal = new RangedCrossbowAttackGoal((Monster) this, 1.0, CROSSBOW_RANGE);
		}
		return cmsj$crossbowGoal;
	}
}
