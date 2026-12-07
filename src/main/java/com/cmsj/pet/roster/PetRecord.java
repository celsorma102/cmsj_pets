package com.cmsj.pet.roster;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.entity.EntityType;

import java.util.Optional;
import java.util.UUID;

/**
 * One pet in a player's roster. Active pets live in the world and the record only caches what the
 * pets screen shows; stored pets live only here, as the full saved entity in {@code data}.
 *
 * @param level    cached pet level (the saved entity or live pet is the source of truth)
 * @param storedAt  game time when the pet was stored (stored pets rest and heal), 0 for active pets
 * @param recoverAt overworld game time until which a knocked-out pet cannot be summoned, see {@link com.cmsj.pet.PetDowned}
 */
public record PetRecord(UUID id, EntityType<?> type, Component name, boolean stored, boolean favorite,
						float health, float maxHealth, float hunger, Optional<GlobalPos> lastPos,
						Optional<CompoundTag> data, long storedAt, int level, float xp, long recoverAt) {
	public static final Codec<PetRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			UUIDUtil.CODEC.fieldOf("id").forGetter(PetRecord::id),
			BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("type").forGetter(PetRecord::type),
			ComponentSerialization.CODEC.fieldOf("name").forGetter(PetRecord::name),
			Codec.BOOL.optionalFieldOf("stored", false).forGetter(PetRecord::stored),
			Codec.BOOL.optionalFieldOf("favorite", false).forGetter(PetRecord::favorite),
			Codec.FLOAT.optionalFieldOf("health", 0.0F).forGetter(PetRecord::health),
			Codec.FLOAT.optionalFieldOf("max_health", 0.0F).forGetter(PetRecord::maxHealth),
			Codec.FLOAT.optionalFieldOf("hunger", 20.0F).forGetter(PetRecord::hunger),
			GlobalPos.CODEC.optionalFieldOf("last_pos").forGetter(PetRecord::lastPos),
			CompoundTag.CODEC.optionalFieldOf("data").forGetter(PetRecord::data),
			Codec.LONG.optionalFieldOf("stored_at", 0L).forGetter(PetRecord::storedAt),
			Codec.INT.optionalFieldOf("level", 1).forGetter(PetRecord::level),
			Codec.FLOAT.optionalFieldOf("xp", 0.0F).forGetter(PetRecord::xp),
			Codec.LONG.optionalFieldOf("recover_at", 0L).forGetter(PetRecord::recoverAt)
	).apply(instance, PetRecord::new));

	public PetRecord withFavorite(boolean favorite) {
		return new PetRecord(id, type, name, stored, favorite, health, maxHealth, hunger, lastPos, data, storedAt, level, xp, recoverAt);
	}

	public PetRecord withLive(Component name, float health, float maxHealth, float hunger, GlobalPos pos, int level, float xp) {
		return new PetRecord(id, type, name, stored, favorite, health, maxHealth, hunger, Optional.of(pos), data, storedAt, level, xp, recoverAt);
	}

	public PetRecord asStored(CompoundTag data, long storedAt) {
		return new PetRecord(id, type, name, true, favorite, health, maxHealth, hunger, lastPos, Optional.of(data), storedAt, level, xp, recoverAt);
	}

	public PetRecord asActive() {
		return new PetRecord(id, type, name, false, favorite, health, maxHealth, hunger, lastPos, Optional.empty(), 0L, level, xp, recoverAt);
	}

	public PetRecord withRecoverAt(long recoverAt) {
		return new PetRecord(id, type, name, stored, favorite, health, maxHealth, hunger, lastPos, data, storedAt, level, xp, recoverAt);
	}
}
