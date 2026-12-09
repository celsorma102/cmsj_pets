package com.cmsj.pet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Data attached to any vanilla {@link net.minecraft.world.entity.Mob} that became a pet.
 * Immutable: change it with the {@code with*} methods and attach the result again.
 *
 * @param hunger   0 (starving) to {@link #MAX_HUNGER} (full), like the player's food bar
 * @param level    1 to the max level of the pet's profile
 * @param xp       experience inside the current level
 * @param xpNeeded experience the current level needs, 0 at the max level. Derived from the
 *                 pet profile: synced to clients for the screens but not saved
 * @param skills   learned skill ranks by node id, see {@link com.cmsj.pet.skill.PetSkills}
 */
public record PetData(UUID owner, PetOrder order, PetStance stance, float hunger, int level, float xp, float xpNeeded,
					  Map<String, Integer> skills) {
	public static final float MAX_HUNGER = 20.0F;

	public static final Codec<PetData> CODEC = RecordCodecBuilder.create(i -> i.group(
			UUIDUtil.CODEC.fieldOf("owner").forGetter(PetData::owner),
			PetOrder.CODEC.optionalFieldOf("order", PetOrder.FOLLOW).forGetter(PetData::order),
			PetStance.CODEC.optionalFieldOf("stance", PetStance.DEFENSIVE).forGetter(PetData::stance),
			Codec.FLOAT.optionalFieldOf("hunger", MAX_HUNGER).forGetter(PetData::hunger),
			Codec.INT.optionalFieldOf("level", 1).forGetter(PetData::level),
			Codec.FLOAT.optionalFieldOf("xp", 0.0F).forGetter(PetData::xp),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("skills", Map.of()).forGetter(PetData::skills)
	).apply(i, (owner, order, stance, hunger, level, xp, skills) -> new PetData(owner, order, stance, hunger, level, xp, 0.0F, Map.copyOf(skills))));

	public static final StreamCodec<ByteBuf, PetData> STREAM_CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, PetData::owner,
			ByteBufCodecs.fromCodec(PetOrder.CODEC, NbtAccounter::defaultQuota), PetData::order,
			ByteBufCodecs.fromCodec(PetStance.CODEC, NbtAccounter::defaultQuota), PetData::stance,
			ByteBufCodecs.FLOAT, PetData::hunger,
			ByteBufCodecs.VAR_INT, PetData::level,
			ByteBufCodecs.FLOAT, PetData::xp,
			ByteBufCodecs.FLOAT, PetData::xpNeeded,
			ByteBufCodecs.<ByteBuf, String, Integer, Map<String, Integer>>map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT, 256)
					.map(Map::copyOf, HashMap::new), PetData::skills,
			PetData::new
	);

	public static PetData of(UUID owner) {
		return new PetData(owner, PetOrder.FOLLOW, PetStance.DEFENSIVE, MAX_HUNGER, 1, 0.0F, 0.0F, Map.of());
	}

	public PetData withOrder(PetOrder order) {
		return new PetData(owner, order, stance, hunger, level, xp, xpNeeded, skills);
	}

	public PetData withStance(PetStance stance) {
		return new PetData(owner, order, stance, hunger, level, xp, xpNeeded, skills);
	}

	public PetData withHunger(float hunger) {
		return new PetData(owner, order, stance, Math.clamp(hunger, 0.0F, MAX_HUNGER), level, xp, xpNeeded, skills);
	}

	public PetData withProgress(int level, float xp, float xpNeeded) {
		return new PetData(owner, order, stance, hunger, level, xp, xpNeeded, skills);
	}

	public PetData withSkills(Map<String, Integer> skills) {
		return new PetData(owner, order, stance, hunger, level, xp, xpNeeded, Map.copyOf(skills));
	}

	public int rank(String node) {
		return skills.getOrDefault(node, 0);
	}
}
