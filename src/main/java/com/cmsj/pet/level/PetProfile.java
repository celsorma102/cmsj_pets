package com.cmsj.pet.level;

import com.cmsj.item.CollarTier;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * How fast a kind of mob gains levels as a pet. Levels give skill points only; see
 * {@link com.cmsj.pet.skill.PetSkills}. Data-driven: {@code data/<namespace>/pet_profiles/<mob namespace>/<mob>.json},
 * with {@code pet_profiles/default.json} for every mob without its own file.
 *
 * @param xpBase         experience level 1 needs; level L needs {@code xpBase * L ^ xpExponent}
 * @param damageXp       experience per point of damage the pet deals
 * @param killXp         experience per point of max health of a mob the pet kills
 * @param collar         the weakest collar that captures this mob
 */
public record PetProfile(int maxLevel, float xpBase, float xpExponent, float damageXp, float killXp, CollarTier collar) {
	public static final PetProfile FALLBACK = new PetProfile(30, 20.0F, 1.35F, 0.5F, 1.0F, CollarTier.LEATHER);

	public static final Codec<PetProfile> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.intRange(1, 100).optionalFieldOf("max_level", FALLBACK.maxLevel()).forGetter(PetProfile::maxLevel),
			Codec.floatRange(1.0F, Float.MAX_VALUE).optionalFieldOf("xp_base", FALLBACK.xpBase()).forGetter(PetProfile::xpBase),
			Codec.floatRange(0.0F, 5.0F).optionalFieldOf("xp_exponent", FALLBACK.xpExponent()).forGetter(PetProfile::xpExponent),
			Codec.floatRange(0.0F, Float.MAX_VALUE).optionalFieldOf("damage_xp", FALLBACK.damageXp()).forGetter(PetProfile::damageXp),
			Codec.floatRange(0.0F, Float.MAX_VALUE).optionalFieldOf("kill_xp", FALLBACK.killXp()).forGetter(PetProfile::killXp),
			CollarTier.CODEC.optionalFieldOf("collar", FALLBACK.collar()).forGetter(PetProfile::collar)
	).apply(i, PetProfile::new));

	public PetProfile withMaxLevel(int newMaxLevel) {
		return new PetProfile(newMaxLevel, xpBase, xpExponent, damageXp, killXp, collar);
	}

	/** Experience needed to go from {@code level} to the next one; 0 at the max level. */
	public float xpToNext(int level) {
		return level >= maxLevel ? 0.0F : (float) Math.round(xpBase * Math.pow(level, xpExponent));
	}
}
