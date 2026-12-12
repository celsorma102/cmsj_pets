package com.cmsj.pet.skill;

import com.cmsj.Cmsj_pets;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** Server to client: the attributes tab of one pet. */
public record PetStatsPayload(int entityId, List<PetStatsReport.Entry> entries) implements CustomPacketPayload {
	public static final Type<PetStatsPayload> TYPE = new Type<>(Cmsj_pets.id("pet_stats"));
	public static final StreamCodec<RegistryFriendlyByteBuf, PetStatsPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, PetStatsPayload::entityId,
			PetStatsReport.Entry.STREAM_CODEC.apply(ByteBufCodecs.list()), PetStatsPayload::entries,
			PetStatsPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
