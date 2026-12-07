package com.cmsj.pet.roster;

import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.level.PetProfiles;
import com.cmsj.pet.Pets;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A player's pets. Each {@link PetCategory} has its own limits: 6 combat pets in the world and 20 owned,
 * 10 sustenance pets in the world and 30 owned. {@link #MAX_ACTIVE_PETS} and {@link #MAX_TOTAL_PETS} are the combat ones.
 * Kept on the player as {@link PetAttachments#ROSTER}.
 */
public final class PetRoster {
	public static final int MAX_ACTIVE_PETS = 6;
	public static final int MAX_TOTAL_PETS = 20;
	/** Stored pets rest: they heal one point of health every this many ticks. */
	public static final int REST_HEAL_INTERVAL = 100;

	private PetRoster() {
	}

	public static List<PetRecord> get(Player player) {
		return player.getAttachedOrCreate(PetAttachments.ROSTER);
	}

	public static Optional<PetRecord> find(Player player, UUID id) {
		return get(player).stream().filter(r -> r.id().equals(id)).findFirst();
	}

	/** Adds the record, or replaces the one with the same pet id. */
	public static void put(Player player, PetRecord record) {
		List<PetRecord> list = new ArrayList<>(get(player));
		for (int i = 0; i < list.size(); i++) {
			if (list.get(i).id().equals(record.id())) {
				list.set(i, record);
				player.setAttached(PetAttachments.ROSTER, list);
				return;
			}
		}
		list.add(record);
		player.setAttached(PetAttachments.ROSTER, list);
	}

	public static boolean remove(Player player, UUID id) {
		List<PetRecord> list = new ArrayList<>(get(player));
		if (list.removeIf(r -> r.id().equals(id))) {
			player.setAttached(PetAttachments.ROSTER, list);
			return true;
		}
		return false;
	}

	public static int activeCount(Player player) {
		return (int) get(player).stream().filter(r -> !r.stored()).count();
	}

	public static int totalCount(Player player) {
		return get(player).size();
	}

	/** Pets of this category in the world. */
	public static int activeCount(Player player, PetCategory category) {
		return (int) get(player).stream().filter(r -> !r.stored() && PetCategory.of(r.type()) == category).count();
	}

	/** Pets of this category owned in all. */
	public static int totalCount(Player player, PetCategory category) {
		return (int) get(player).stream().filter(r -> PetCategory.of(r.type()) == category).count();
	}

	public static Component nameOf(Mob pet) {
		return pet.getCustomName() != null ? pet.getCustomName() : pet.getType().getDescription();
	}

	/** A fresh active record for a pet in the world. */
	public static PetRecord recordOf(Mob pet) {
		return new PetRecord(pet.getUUID(), pet.getType(), nameOf(pet), false, false, pet.getHealth(), pet.getMaxHealth(),
				Pets.getHunger(pet), Optional.of(GlobalPos.of(pet.level().dimension(), pet.blockPosition())), Optional.empty(), 0L,
				levelOf(pet), xpOf(pet), 0L);
	}

	/** Refreshes the cached name, health and position of an active pet. */
	public static PetRecord withLive(PetRecord record, Mob pet) {
		return record.withLive(nameOf(pet), pet.getHealth(), pet.getMaxHealth(), Pets.getHunger(pet),
				GlobalPos.of(pet.level().dimension(), pet.blockPosition()), levelOf(pet), xpOf(pet));
	}

	private static int levelOf(Mob pet) {
		PetData data = Pets.get(pet);
		return data == null ? 1 : data.level();
	}

	private static float xpOf(Mob pet) {
		PetData data = Pets.get(pet);
		return data == null ? 0.0F : data.xp();
	}

	/** The pet if it is loaded in any dimension. */
	public static @Nullable Mob findLoaded(MinecraftServer server, UUID id) {
		for (ServerLevel level : server.getAllLevels()) {
			Entity entity = level.getEntity(id);
			if (entity instanceof Mob mob && mob.isAlive() && Pets.isPet(mob)) {
				return mob;
			}
		}
		return null;
	}

	/** Health a stored pet has after resting since {@code storedAt}. */
	public static float restedHealth(PetRecord record, long gameTime) {
		if (!record.stored() || record.storedAt() <= 0L) {
			return record.health();
		}
		float healed = Math.max(0L, gameTime - record.storedAt()) / (float) REST_HEAL_INTERVAL;
		return Math.min(record.maxHealth(), record.health() + (float) Math.floor(healed));
	}

	/** Sends the roster to the player; with {@code open} the client opens the pets screen. */
	public static void sync(ServerPlayer player, boolean open) {
		MinecraftServer server = player.level().getServer();
		long gameTime = server.overworld().getGameTime();
		List<PetRecord> updated = new ArrayList<>();
		List<RosterEntry> entries = new ArrayList<>();
		for (PetRecord record : get(player)) {
			Mob live = record.stored() ? null : findLoaded(server, record.id());
			if (live != null) {
				record = withLive(record, live);
			}
			updated.add(record);
			float health = restedHealth(record, gameTime);
			entries.add(new RosterEntry(record.id(), record.type(), record.name(), record.stored(), record.favorite(),
					health, record.maxHealth(), record.hunger(), record.lastPos(), live != null,
					live != null && Pets.getOrder(live) == PetOrder.STAY,
					record.level(), record.xp(), PetProfiles.get(record.type()).xpToNext(record.level()),
					live == null ? 0 : PetDowned.ticksLeft(live), (int) Math.max(0L, record.recoverAt() - gameTime)));
		}
		player.setAttached(PetAttachments.ROSTER, updated);
		// Favorites first, then active pets, then stored ones; otherwise in capture order.
		entries.sort(Comparator.comparing((RosterEntry e) -> !e.favorite()).thenComparing(RosterEntry::stored));
		List<Integer> limits = new ArrayList<>();
		for (PetCategory category : PetCategory.values()) {
			limits.add(category.maxActive());
			limits.add(category.maxTotal());
		}
		ServerPlayNetworking.send(player, new RosterPayload(entries, limits, open));
	}

}
