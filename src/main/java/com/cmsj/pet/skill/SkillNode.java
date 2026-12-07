package com.cmsj.pet.skill;

import net.minecraft.world.item.Item;

import java.util.List;

/**
 * One skill of a tree.
 *
 * @param id      unique inside its tree, saved in the pet's data
 * @param key     translation key base: {@code <key>} is the name, {@code <key>.desc} the description with the value as %s
 * @param tier    row in the branch, see {@link SkillBranch#pointsForTier}
 * @param effects what every rank adds; the first one is shown in the description
 */
public record SkillNode(String id, String key, SkillBranch branch, int tier, int maxRank, Item icon, List<Effect> effects) {
	public record Effect(PetStat stat, float perRank) {
	}

	public float value(int rank) {
		return effects.isEmpty() ? 0.0F : effects.getFirst().perRank() * rank;
	}

	public PetStat mainStat() {
		return effects.getFirst().stat();
	}
}
