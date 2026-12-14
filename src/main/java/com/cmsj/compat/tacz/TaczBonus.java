package com.cmsj.compat.tacz;

import com.cmsj.pet.Pets;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;

/**
 * What a pet of the skeleton family (skeleton, stray, bogged, wither skeleton, parched) is better at with a gun.
 * The bonuses grow from level 1 to 30. No TACZ class is used here, so the mixins can call it freely.
 */
public final class TaczBonus {
	private static final int TOP_LEVEL = 30;

	private TaczBonus() {
	}

	public static boolean marksman(LivingEntity shooter) {
		return shooter instanceof AbstractSkeleton skeleton && Pets.isPet(skeleton);
	}

	private static float grown(LivingEntity shooter, float atLevelOne, float atTopLevel) {
		float share = Math.clamp((Pets.get((Mob) shooter).level() - 1) / (float) (TOP_LEVEL - 1), 0.0F, 1.0F);
		return atLevelOne + (atTopLevel - atLevelOne) * share;
	}

	/** Multiplies the bullet spread. */
	public static float spread(LivingEntity shooter) {
		return marksman(shooter) ? grown(shooter, 0.75F, 0.5F) : 1.0F;
	}

	/** How much faster the reload goes. */
	public static float reloadSpeed(LivingEntity shooter) {
		return marksman(shooter) ? grown(shooter, 0.10F, 0.33F) : 0.0F;
	}

	/** Multiplies the bullet damage. */
	public static float damage(LivingEntity shooter) {
		return marksman(shooter) ? grown(shooter, 1.05F, 1.10F) : 1.0F;
	}

	public static double range(LivingEntity shooter) {
		return marksman(shooter) ? 32.0 : 24.0;
	}
}
