package com.cmsj.pet.roster;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.PetCategory;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/**
 * Server to client: the player's whole roster. {@code open} asks the client to open the pets screen.
 * {@code limits} are the server's limits, in world then owned, for each category in order.
 */
public record RosterPayload(List<RosterEntry> entries, List<Integer> limits, boolean open) implements CustomPacketPayload {
	public static final Type<RosterPayload> TYPE = new Type<>(Cmsj_pets.id("roster"));
	public static final StreamCodec<RegistryFriendlyByteBuf, RosterPayload> CODEC = StreamCodec.composite(
			RosterEntry.STREAM_CODEC.apply(ByteBufCodecs.list(PetCategory.MAX_OWNED)), RosterPayload::entries,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(6)), RosterPayload::limits,
			ByteBufCodecs.BOOL, RosterPayload::open,
			RosterPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
