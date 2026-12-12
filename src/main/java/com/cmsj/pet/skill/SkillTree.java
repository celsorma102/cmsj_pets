package com.cmsj.pet.skill;

import com.cmsj.pet.PetCategory;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The skills one kind of pet can learn.
 *
 * @param category the kind of pet the tree is for, which names its branches (Damage / Production / Travel…)
 */
public record SkillTree(String id, List<SkillNode> nodes, PetCategory category) {
	/** The tree as the server sends it to the client, already resolved. */
	public static final Codec<SkillTree> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("id").forGetter(SkillTree::id),
			SkillNode.CODEC.listOf().fieldOf("nodes").forGetter(SkillTree::nodes),
			PetCategory.CODEC.fieldOf("category").forGetter(SkillTree::category)
	).apply(i, SkillTree::new));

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
