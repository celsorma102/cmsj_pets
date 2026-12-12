package com.cmsj.pet.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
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
	/** The node as the server sends it to the client, already resolved. */
	public static final Codec<SkillNode> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("id").forGetter(SkillNode::id),
			Codec.STRING.fieldOf("key").forGetter(SkillNode::key),
			SkillBranch.CODEC.fieldOf("branch").forGetter(SkillNode::branch),
			Codec.INT.fieldOf("tier").forGetter(SkillNode::tier),
			Codec.INT.fieldOf("max_rank").forGetter(SkillNode::maxRank),
			BuiltInRegistries.ITEM.byNameCodec().fieldOf("icon").forGetter(SkillNode::icon),
			Effect.CODEC.listOf().fieldOf("effects").forGetter(SkillNode::effects)
	).apply(i, SkillNode::new));

	public record Effect(PetStat stat, float perRank) {
		public static final Codec<Effect> CODEC = RecordCodecBuilder.create(i -> i.group(
				PetStat.CODEC.fieldOf("stat").forGetter(Effect::stat),
				Codec.FLOAT.fieldOf("per_rank").forGetter(Effect::perRank)
		).apply(i, Effect::new));
	}

	public float value(int rank) {
		return effects.isEmpty() ? 0.0F : effects.getFirst().perRank() * rank;
	}

	public PetStat mainStat() {
		return effects.getFirst().stat();
	}
}
