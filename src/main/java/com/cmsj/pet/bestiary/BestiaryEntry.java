package com.cmsj.pet.bestiary;

import com.cmsj.item.CollarTier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EntityType;

import java.util.Locale;

/** One page of the bestiary as the server sends it: a capturable mob, and whether the player has defeated one. */
public record BestiaryEntry(EntityType<?> type, boolean unlocked, CollarTier collar, int maxLevel, Capture capture) {
	public static final StreamCodec<RegistryFriendlyByteBuf, BestiaryEntry> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.registry(Registries.ENTITY_TYPE), BestiaryEntry::type,
			ByteBufCodecs.BOOL, BestiaryEntry::unlocked,
			ByteBufCodecs.idMapper(i -> CollarTier.values()[Math.floorMod(i, CollarTier.values().length)], CollarTier::ordinal), BestiaryEntry::collar,
			ByteBufCodecs.VAR_INT, BestiaryEntry::maxLevel,
			ByteBufCodecs.idMapper(i -> Capture.values()[Math.floorMod(i, Capture.values().length)], Capture::ordinal), BestiaryEntry::capture,
			BestiaryEntry::new);

	/** How the mob accepts a collar, see {@code PetInteractions.tryCapture}. Text: screen.cmsj_pets.bestiary.capture.<name>. */
	public enum Capture {
		/** Any time. */
		ANY,
		/** Hostiles: at or below a share of their health. */
		WEAKENED,
		/** Sustenance pets: only young. */
		BABY,
		/** Young, or once tamed by the player (cats). */
		BABY_OR_TAMED,
		/** After the vanilla taming (horses, llamas, nautiluses; parrots). */
		TAMED,
		/** Only skeleton horses from a skeleton trap are tamed. */
		TRAP,
		/** Only iron golems built by players. */
		PLAYER_BUILT;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}
	}
}
