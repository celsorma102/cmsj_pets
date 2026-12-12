package com.cmsj.pet;

import com.cmsj.pet.goal.HuntPassivePetGoal;
import com.cmsj.pet.goal.PetGoals;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.roster.PetRoster;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import org.jspecify.annotations.Nullable;

/** Server-side rules that keep pets working after load and stop friendly fire. */
public final class PetEvents {
	private PetEvents() {
	}

	public static void init() {
		// Goals are not saved: re-apply the owner goals every time a pet is loaded.
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Mob mob && PetMinions.isMinion(mob)) {
				PetMinions.onLoad(mob, level);
				return;
			}
			if (entity instanceof Monster monster && !Pets.isPet(monster)) {
				HuntPassivePetGoal.addTo(monster);
			}
			if (entity instanceof Mob mob && Pets.isPet(mob)) {
				PetGoals.apply(mob);
				Pets.showName(mob);
				PetLevels.refresh(mob);
				adopt(mob, level);
			}
		});

		// Last known name, health and place of pets that leave the loaded world.
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			// The entity is already marked removed here: skip deaths and discards, keep chunk unloads and dimension changes.
			Entity.RemovalReason reason = entity.getRemovalReason();
			if (entity instanceof Mob mob && Pets.isPet(mob) && !PetMinions.isMinion(mob) && (reason == null || !reason.shouldDestroy())) {
				ServerPlayer owner = ownerOnline(mob, level);
				if (owner != null) {
					PetRoster.find(owner, mob.getUUID())
							.filter(record -> !record.stored())
							.ifPresent(record -> PetRoster.put(owner, PetRoster.withLive(record, mob)));
				}
			}
		});

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> Pets.purgeDeadPets(server, handler.getPlayer()));

		// No friendly fire: owner and pets never hurt each other (arrows, explosions, sweeps).
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			Entity attacker = source.getEntity();
			return attacker == null || !Pets.sameTeam(attacker, entity);
		});

		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			PetData data = Pets.get(entity);
			if (data != null && entity.level().getServer() != null && !PetMinions.isMinion(entity)) {
				Pets.forget(entity.level().getServer(), data.owner(), entity.getUUID());
			}
		});
	}

	/** A pet whose owner has no record of it (captured before the roster existed): add it while there is room. */
	private static void adopt(Mob pet, ServerLevel level) {
		ServerPlayer owner = ownerOnline(pet, level);
		if (owner != null && PetRoster.find(owner, pet.getUUID()).isEmpty() && PetRoster.totalCount(owner, PetCategory.of(pet)) < PetCategory.of(pet).maxTotal()) {
			PetRoster.put(owner, PetRoster.recordOf(pet));
		}
	}

	private static @Nullable ServerPlayer ownerOnline(Mob pet, ServerLevel level) {
		PetData data = Pets.get(pet);
		return data == null ? null : level.getServer().getPlayerList().getPlayer(data.owner());
	}
}
