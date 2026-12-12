package com.cmsj.pet.bestiary;

import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetConfig;
import com.cmsj.pet.PetData;
import com.cmsj.pet.Pets;
import com.cmsj.pet.bestiary.BestiaryEntry.Capture;
import com.cmsj.pet.level.PetProfile;
import com.cmsj.pet.level.PetProfiles;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The bestiary: a page for every capturable mob, unlocked for a player the first time they (or one of their pets)
 * defeat a mob of that kind.
 */
public final class PetBestiary {
	/** How each mob accepts a collar: worked out once from a throwaway instance. */
	private static final Map<EntityType<?>, Capture> CAPTURE = new HashMap<>();

	private PetBestiary() {
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(BestiaryPayload.TYPE, BestiaryPayload.CODEC);
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			ServerPlayer player = defeater(source.getEntity());
			if (player != null && victim.getType().builtInRegistryHolder().is(Pets.CAPTURABLE)) {
				unlock(player, victim.getType());
			}
		});
	}

	/** The player credited with a defeat: the killer, or the owner of the pet that killed. */
	private static @Nullable ServerPlayer defeater(@Nullable Entity killer) {
		if (killer instanceof ServerPlayer player) {
			return player;
		}
		if (killer instanceof Mob pet && Pets.isPet(pet) && pet.level().getServer() != null) {
			PetData data = Pets.get(pet);
			return data == null ? null : pet.level().getServer().getPlayerList().getPlayer(data.owner());
		}
		return null;
	}

	public static Set<Identifier> known(ServerPlayer player) {
		return new LinkedHashSet<>(player.getAttachedOrElse(PetAttachments.BESTIARY, List.of()));
	}

	public static boolean knows(ServerPlayer player, EntityType<?> type) {
		return known(player).contains(EntityType.getKey(type));
	}

	/** Unlocks the page of {@code type}; tells the player the first time. */
	public static void unlock(ServerPlayer player, EntityType<?> type) {
		Set<Identifier> known = known(player);
		if (!known.add(EntityType.getKey(type))) {
			return;
		}
		player.setAttached(PetAttachments.BESTIARY, List.copyOf(known));
		player.sendSystemMessage(Component.translatable("message.cmsj_pets.bestiary.unlocked", type.getDescription())
				.withStyle(ChatFormatting.GOLD));
		player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	/** Sends the bestiary to the player; the client opens it. */
	public static void send(ServerPlayer player) {
		Set<Identifier> known = known(player);
		List<BestiaryEntry> entries = new ArrayList<>();
		for (Holder<EntityType<?>> holder : BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(Pets.CAPTURABLE)) {
			EntityType<?> type = holder.value();
			if (PetConfig.disabled(type)) {
				continue;
			}
			PetProfile profile = PetProfiles.get(type);
			entries.add(new BestiaryEntry(type, known.contains(EntityType.getKey(type)), profile.collar(), profile.maxLevel(),
					capture(player.level(), type)));
		}
		entries.sort(Comparator.comparing((BestiaryEntry e) -> PetCategory.of(e.type()).ordinal())
				.thenComparing(e -> EntityType.getKey(e.type()).getPath()));
		ServerPlayNetworking.send(player, new BestiaryPayload(entries, Math.round(PetConfig.get().hostileCaptureHealth() * 100.0F)));
	}

	/** How {@code type} accepts a collar, mirroring {@code PetInteractions.tryCapture}. */
	public static Capture capture(ServerLevel level, EntityType<?> type) {
		return CAPTURE.computeIfAbsent(type, t -> {
			if (t == EntityTypes.IRON_GOLEM) {
				return Capture.PLAYER_BUILT;
			}
			if (t == EntityTypes.SKELETON_HORSE) {
				return Capture.TRAP;
			}
			Entity sample = t.create(level, EntitySpawnReason.LOAD);
			PetCategory category = PetCategory.of(t);
			if (category == PetCategory.SUSTENANCE) {
				if (t == EntityTypes.PARROT) {
					return Capture.TAMED;
				}
				if (PetCategory.hasNoYoung(t)) {
					return Capture.ANY;
				}
				return sample instanceof TamableAnimal ? Capture.BABY_OR_TAMED : Capture.BABY;
			}
			if (category == PetCategory.MOUNT && t != EntityTypes.CAMEL && t != EntityTypes.CAMEL_HUSK
					&& (sample instanceof AbstractHorse || sample instanceof TamableAnimal)) {
				return Capture.TAMED;
			}
			return sample instanceof Enemy ? Capture.WEAKENED : Capture.ANY;
		});
	}
}
