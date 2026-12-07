package com.cmsj.menu;

import com.cmsj.Cmsj_pets;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: rename the pet whose screen is open. */
public record RenamePetPayload(String name) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<RenamePetPayload> TYPE = new CustomPacketPayload.Type<>(Cmsj_pets.id("rename_pet"));
	public static final StreamCodec<ByteBuf, RenamePetPayload> CODEC = ByteBufCodecs.stringUtf8(PetMenus.MAX_NAME_LENGTH * 4)
			.map(RenamePetPayload::new, RenamePetPayload::name);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
