package com.cmsj.pet.skill;

import com.cmsj.pet.PetCategory;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The skills one kind of pet can learn.
 *
 * @param category the kind of pet the tree is for, which names its branches (Damage / Production / Travel…)
 */
public record SkillTree(String id, List<SkillNode> nodes, PetCategory category) {
	public @Nullable SkillNode node(String nodeId) {
		for (SkillNode node : nodes) {
			if (node.id().equals(nodeId)) {
				return node;
			}
		}
		return null;
	}

	public List<SkillNode> nodes(SkillBranch branch, int tier) {
		return nodes.stream().filter(n -> n.branch() == branch && n.tier() == tier).toList();
	}

	public int totalRanks() {
		return nodes.stream().mapToInt(SkillNode::maxRank).sum();
	}

	public boolean sustenance() {
		return category == PetCategory.SUSTENANCE;
	}
}
