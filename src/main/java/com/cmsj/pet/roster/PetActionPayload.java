package com.cmsj.pet.roster;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.PetCategory;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** Client to server: a button of the pets screen. {@code pet} is ignored by actions that are not about one pet. */
public record PetActionPayload(Action action, UUID pet) implements CustomPacketPayload {
	public static final Type<PetActionPayload> TYPE = new Type<>(Cmsj_pets.id("pet_action"));
	public static final StreamCodec<FriendlyByteBuf, PetActionPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.idMapper(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal), PetActionPayload::action,
			UUIDUtil.STREAM_CODEC, PetActionPayload::pet,
			PetActionPayload::new);

	public static final UUID NONE = new UUID(0L, 0L);

	public static PetActionPayload of(Action action) {
		return new PetActionPayload(action, NONE);
	}

	/** An action for every pet of one category (store all, recall all): the category rides in the pet id. */
	public static PetActionPayload of(Action action, PetCategory category) {
		return new PetActionPayload(action, new UUID(0L, category.ordinal() + 1L));
	}

	/** The category {@link #of(Action, com.cmsj.pet.PetCategory)} put in the id, or null for every pet. */
	public static @Nullable PetCategory categoryOf(UUID id) {
		PetCategory[] values = PetCategory.values();
		return id.getMostSignificantBits() == 0L && id.getLeastSignificantBits() >= 1 && id.getLeastSignificantBits() <= values.length
				? values[(int) id.getLeastSignificantBits() - 1] : null;
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public enum Action {
		/** Send the roster and open the screen. */
		OPEN,
		/** Send the roster again (the open screen refreshes health and positions). */
		REFRESH,
		STORE,
		SUMMON,
		RECALL,
		LOCATE,
		RELEASE,
		FAVORITE,
		/** Follow or stay, for a loaded pet. */
		TOGGLE_ORDER,
		STORE_ALL,
		RECALL_ALL,
		/** Send the bestiary and open it. */
		BESTIARY
	}
}
