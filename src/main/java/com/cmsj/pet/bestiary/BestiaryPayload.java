package com.cmsj.pet.bestiary;

import com.cmsj.Cmsj_pets;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** Server to client: the player's bestiary, and the health share hostiles must be at to accept a collar. */
public record BestiaryPayload(List<BestiaryEntry> entries, int weakenedPercent) implements CustomPacketPayload {
	public static final Type<BestiaryPayload> TYPE = new Type<>(Cmsj_pets.id("bestiary"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BestiaryPayload> CODEC = StreamCodec.composite(
			BestiaryEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), BestiaryPayload::entries,
			ByteBufCodecs.VAR_INT, BestiaryPayload::weakenedPercent,
			BestiaryPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
