package com.cmsj.compat.tacz;

import com.cmsj.pet.Pets;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;

/**
 * How a pet's level shapes its gun fighting: weak at first and very strong near level 30. Every pet gets longer bursts
 * with shorter pauses; pets of the skeleton family (skeleton, stray, bogged, wither skeleton, parched) also go from
 * worse than the others to much better in damage, aim, reload and range. No TACZ class is used here, so the mixins can
 * call it freely.
 */
public final class TaczBonus {
	private static final int TOP_LEVEL = 30;
	private static final double MAX_RANGE = 64.0;

	private TaczBonus() {
	}

	public static boolean marksman(LivingEntity shooter) {
		return shooter instanceof AbstractSkeleton skeleton && Pets.isPet(skeleton);
	}

	/** From the first value at level 1 to the second at level 30, growing faster the higher the level. */
	private static float grown(LivingEntity shooter, float atLevelOne, float atTopLevel) {
		float share = Math.clamp((Pets.get((Mob) shooter).level() - 1) / (float) (TOP_LEVEL - 1), 0.0F, 1.0F);
		return atLevelOne + (atTopLevel - atLevelOne) * share * share;
	}

	/** Bullets in a burst, more with levels, by the type of the gun. */
	public static int burst(Mob pet, GunProfile gun) {
		return Math.round(grown(pet, gun.burstAtLevelOne, gun.burstAtTopLevel));
	}

	/** Ticks between bursts. */
	public static int pause(Mob pet, GunProfile gun) {
		return Math.round(grown(pet, 30.0F, 8.0F) * gun.pause);
	}

	/** Multiplies the bullet spread. */
	public static float spread(LivingEntity shooter) {
		return marksman(shooter) ? grown(shooter, 1.4F, 0.3F) : 1.0F;
	}

	/** How much faster (slower, when negative) the reload goes. */
	public static float reloadSpeed(LivingEntity shooter) {
		return marksman(shooter) ? grown(shooter, -0.3F, 0.6F) : 0.0F;
	}

	/** Multiplies the bullet damage, on top of the pet's strength share. */
	public static float damage(LivingEntity shooter) {
		return marksman(shooter) ? grown(shooter, 0.7F, 1.6F) : 1.0F;
	}

	/** From how far the pet shoots this type of gun: skeletons from closer at first, much farther later. */
	public static double range(LivingEntity shooter, GunProfile gun) {
		return marksman(shooter) ? Math.min(MAX_RANGE, gun.range * grown(shooter, 0.8F, 1.6F)) : gun.range;
	}
}
