package com.cmsj.pet.skill;

import com.cmsj.Cmsj_pets;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server, from the skills screen. {@code node} is only used by LEARN. */
public record PetSkillPayload(int entityId, Action action, String node) implements CustomPacketPayload {
	public static final Type<PetSkillPayload> TYPE = new Type<>(Cmsj_pets.id("pet_skill"));
	public static final StreamCodec<FriendlyByteBuf, PetSkillPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, PetSkillPayload::entityId,
			ByteBufCodecs.idMapper(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal), PetSkillPayload::action,
			ByteBufCodecs.stringUtf8(64), PetSkillPayload::node,
			PetSkillPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public enum Action {
		LEARN,
		RESET,
		/** Back to the pet's status screen (equipment and orders). */
		OPEN_STATUS,
		/** Send the attributes tab (the client opens or refreshes it). */
		OPEN_STATS
	}
}
