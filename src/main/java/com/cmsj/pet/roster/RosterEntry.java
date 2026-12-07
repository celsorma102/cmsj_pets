package com.cmsj.pet.roster;

import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EntityType;

import java.util.Optional;
import java.util.UUID;

/**
 * What the pets screen knows about one pet. {@code loaded} is true when the pet is in a loaded chunk right now;
 * {@code staying} when it is loaded and ordered to stay. {@code xpNeeded} is 0 at the max level.
 * {@code downedTicks}: ticks left before a downed pet is knocked out (0 when standing);
 * {@code recoverTicks}: ticks before a knocked-out pet can be summoned again.
 */
public record RosterEntry(UUID id, EntityType<?> type, Component name, boolean stored, boolean favorite,
						 float health, float maxHealth, float hunger, Optional<GlobalPos> pos, boolean loaded,
						 boolean staying, int level, float xp, float xpNeeded, int downedTicks, int recoverTicks) {
	private static final StreamCodec<RegistryFriendlyByteBuf, EntityType<?>> TYPE = ByteBufCodecs.registry(Registries.ENTITY_TYPE);
	private static final StreamCodec<io.netty.buffer.ByteBuf, Optional<GlobalPos>> POS = GlobalPos.STREAM_CODEC.apply(ByteBufCodecs::optional);

	public static final StreamCodec<RegistryFriendlyByteBuf, RosterEntry> STREAM_CODEC = StreamCodec.of(
			(buf, e) -> {
				UUIDUtil.STREAM_CODEC.encode(buf, e.id());
				TYPE.encode(buf, e.type());
				ComponentSerialization.STREAM_CODEC.encode(buf, e.name());
				buf.writeBoolean(e.stored());
				buf.writeBoolean(e.favorite());
				buf.writeFloat(e.health());
				buf.writeFloat(e.maxHealth());
				buf.writeFloat(e.hunger());
				POS.encode(buf, e.pos());
				buf.writeBoolean(e.loaded());
				buf.writeBoolean(e.staying());
				buf.writeVarInt(e.level());
				buf.writeFloat(e.xp());
				buf.writeFloat(e.xpNeeded());
				buf.writeVarInt(e.downedTicks());
				buf.writeVarInt(e.recoverTicks());
			},
			buf -> new RosterEntry(UUIDUtil.STREAM_CODEC.decode(buf), TYPE.decode(buf), ComponentSerialization.STREAM_CODEC.decode(buf),
					buf.readBoolean(), buf.readBoolean(), buf.readFloat(), buf.readFloat(), buf.readFloat(), POS.decode(buf),
					buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readFloat(), buf.readFloat(),
					buf.readVarInt(), buf.readVarInt()));

	public boolean downed() {
		return downedTicks > 0;
	}

	public boolean recovering() {
		return recoverTicks > 0;
	}
}
