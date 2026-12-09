package com.cmsj.pet.skill;

import com.cmsj.Cmsj_pets;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** Server to client: every skill tree, resolved, sent when the player joins and on every reload. */
public record SkillTreesPayload(List<SkillTree> trees) implements CustomPacketPayload {
	public static final Type<SkillTreesPayload> TYPE = new Type<>(Cmsj_pets.id("skill_trees"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SkillTreesPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.fromCodec(SkillTree.CODEC, NbtAccounter::defaultQuota).apply(ByteBufCodecs.list()), SkillTreesPayload::trees,
			SkillTreesPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
