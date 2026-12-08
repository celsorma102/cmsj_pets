package com.cmsj.pet.skill;

import com.cmsj.pet.PetCategory;
import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** The three branches of every skill tree. */
public enum SkillBranch implements StringRepresentable {
	DAMAGE("damage", 0xFFA8321E),
	UTILITY("utility", 0xFF2F7A3A),
	RESISTANCE("resistance", 0xFF2F5A9A);

	public static final Codec<SkillBranch> CODEC = StringRepresentable.fromEnum(SkillBranch::values);

	/** Points that must be spent in a branch before each tier opens. */
	private static final int[] TIER_POINTS = {0, 3, 6, 10};

	private final String name;
	private final int color;

	SkillBranch(String name, int color) {
		this.name = name;
		this.color = color;
	}

	@Override
	public String getSerializedName() {
		return name;
	}

	public int color() {
		return color;
	}

	/**
	 * Name of the branch in the language file. Sustenance trees call their branches Production, Support and Vitality;
	 * mount trees Travel, Cargo and Resistance.
	 */
	public String key(PetCategory category) {
		return switch (category) {
			case COMBAT -> name;
			case SUSTENANCE -> switch (this) {
				case DAMAGE -> "production";
				case UTILITY -> "support";
				case RESISTANCE -> "vitality";
			};
			case MOUNT -> switch (this) {
				case DAMAGE -> "travel";
				case UTILITY -> "cargo";
				case RESISTANCE -> name;
			};
		};
	}

	public static int tierCount() {
		return TIER_POINTS.length;
	}

	public static int pointsForTier(int tier) {
		return TIER_POINTS[Math.clamp(tier, 0, TIER_POINTS.length - 1)];
	}
}
