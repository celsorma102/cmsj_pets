package com.cmsj.pet;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.goal.PetGoals;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.roster.PetRoster;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Entry point for everything that asks "is this a pet, and whose?". */
public final class Pets {
	/** Mobs the Collar can capture. Data-driven: {@code data/cmsj_pets/tags/entity_type/capturable.json}. */
	public static final TagKey<EntityType<?>> CAPTURABLE = TagKey.create(Registries.ENTITY_TYPE, Cmsj_pets.id("capturable"));

	/** Mobs whose armor and held items can be changed in the pet screen: {@code data/cmsj_pets/tags/entity_type/has_equipment.json}. */
	public static final TagKey<EntityType<?>> HAS_EQUIPMENT = TagKey.create(Registries.ENTITY_TYPE, Cmsj_pets.id("has_equipment"));

	private Pets() {
	}

	public static @Nullable PetData get(Entity entity) {
		return entity.getAttached(PetAttachments.PET);
	}

	public static boolean isPet(Entity entity) {
		return entity instanceof Mob && entity.hasAttached(PetAttachments.PET);
	}

	public static boolean isOwnedBy(Entity entity, Player player) {
		PetData data = get(entity);
		return data != null && data.owner().equals(player.getUUID());
	}

	/** The owner's UUID for a pet, the player's own UUID for a player, otherwise null. */
	public static @Nullable UUID teamOf(Entity entity) {
		if (entity instanceof Player player) {
			return player.getUUID();
		}
		PetData data = get(entity);
		return data == null ? null : data.owner();
	}

	/**
	 * True when two entities must never hurt or target each other:
	 * the same entity, a pet and its owner, or two pets of the same owner.
	 */
	public static boolean sameTeam(Entity a, Entity b) {
		if (a == b) {
			return true;
		}
		if (!isPet(a) && !isPet(b)) {
			return false;
		}
		UUID teamA = teamOf(a);
		return teamA != null && teamA.equals(teamOf(b));
	}

	public static @Nullable Player getOwner(Mob pet) {
		PetData data = get(pet);
		return data == null ? null : pet.level().getPlayerByUUID(data.owner());
	}

	public static PetOrder getOrder(Mob pet) {
		PetData data = get(pet);
		return data == null ? PetOrder.FOLLOW : data.order();
	}

	public static void setOrder(Mob pet, PetOrder order) {
		PetData data = get(pet);
		if (data != null) {
			pet.setAttached(PetAttachments.PET, data.withOrder(order));
		}
	}

	public static PetStance getStance(Mob pet) {
		PetData data = get(pet);
		return data == null ? PetStance.DEFENSIVE : data.stance();
	}

	public static void setStance(Mob pet, PetStance stance) {
		PetData data = get(pet);
		if (data != null) {
			pet.setAttached(PetAttachments.PET, data.withStance(stance));
			if (stance == PetStance.PASSIVE) {
				pet.setTarget(null);
			}
		}
	}

	/** True when the pet may pick a fight: following the owner and not passive. */
	public static boolean mayFight(Mob pet) {
		PetData data = get(pet);
		return data != null && data.order() == PetOrder.FOLLOW && data.stance() != PetStance.PASSIVE && PetCategory.fights(pet);
	}

	public static float getHunger(Mob pet) {
		PetData data = get(pet);
		return data == null ? PetData.MAX_HUNGER : data.hunger();
	}

	public static void setHunger(Mob pet, float hunger) {
		PetData data = get(pet);
		if (data != null && data.hunger() != hunger) {
			pet.setAttached(PetAttachments.PET, data.withHunger(hunger));
		}
	}

	/** Whether this kind of mob shows armor and hand slots in the pet screen. */
	public static boolean hasEquipment(Mob pet) {
		return pet.is(HAS_EQUIPMENT);
	}

	/** Turns a vanilla mob into a pet of {@code owner}. The mob keeps all its own attack behaviour. */
	public static void makePet(Mob mob, ServerPlayer owner) {
		mob.setAttached(PetAttachments.PET, PetData.of(owner.getUUID()));
		mob.setPersistenceRequired();
		mob.setTarget(null);
		showName(mob);
		if (mob instanceof AbstractHorse horse && !horse.isTamed()) {
			horse.tameWithName(owner);
		}
		PetGoals.apply(mob);
		PetLevels.refresh(mob);
		PetRoster.put(owner, PetRoster.recordOf(mob));
	}

	/**
	 * Pets always show their name above the head. Without a custom name, the name is the mob's own
	 * (translatable, so each player sees it in their language).
	 */
	public static void showName(Mob pet) {
		if (pet.getCustomName() == null) {
			pet.setCustomName(pet.getType().getDescription());
		}
		pet.setCustomNameVisible(true);
	}

	/** Renames a pet; an empty name goes back to the mob's own name. */
	public static void rename(Mob pet, String name) {
		pet.setCustomName(name.isEmpty() ? pet.getType().getDescription() : Component.literal(name));
		pet.setCustomNameVisible(true);
	}

	/**
	 * Takes a dead pet out of its owner's roster. If the owner is offline, the pet is remembered on the
	 * overworld and removed when they join ({@link #purgeDeadPets}).
	 */
	public static void forget(MinecraftServer server, UUID owner, UUID pet) {
		ServerPlayer player = server.getPlayerList().getPlayer(owner);
		if (player != null) {
			PetRoster.remove(player, pet);
			return;
		}
		List<UUID> dead = new ArrayList<>(server.overworld().getAttachedOrCreate(PetAttachments.DEAD_PETS));
		dead.add(pet);
		server.overworld().setAttached(PetAttachments.DEAD_PETS, dead);
	}

	public static void purgeDeadPets(MinecraftServer server, ServerPlayer player) {
		List<UUID> dead = server.overworld().getAttachedOrCreate(PetAttachments.DEAD_PETS);
		if (dead.isEmpty()) {
			return;
		}
		List<UUID> remaining = new ArrayList<>();
		for (UUID pet : dead) {
			if (!PetRoster.remove(player, pet)) {
				remaining.add(pet);
			}
		}
		if (remaining.size() != dead.size()) {
			server.overworld().setAttached(PetAttachments.DEAD_PETS, remaining);
		}
	}
}
