package com.cmsj.pet.kind;

import com.cmsj.pet.PetData;
import com.cmsj.pet.Pets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;

/**
 * What whole families of vanilla mobs need to work as pets, whatever their kind: tamable animals and horses are
 * tamed by their owner (so they trust them and can be ridden), illagers never join a raid. What one kind of mob
 * needs is in its {@link PetKind}.
 */
public final class PetKinds {
	private PetKinds() {
	}

	/** Can {@code player} capture this mob, as far as vanilla ownership goes (tamed wolves, horses…)? */
	public static boolean ownedBySomeoneElse(Mob mob, Player player) {
		if (mob instanceof OwnableEntity ownable) {
			EntityReference<LivingEntity> owner = ownable.getOwnerReference();
			return owner != null && !owner.getUUID().equals(player.getUUID());
		}
		return false;
	}

	/** Called when a mob becomes a pet or is loaded as one, after its owner goals were set. */
	public static void prepare(Mob mob) {
		if (Pets.get(mob) == null) {
			return;
		}
		if (mob instanceof Raider raider) {
			// A pet illager never joins a raid.
			raider.setCanJoinRaid(false);
		}
		PetKindEvents.prepare(mob);
	}

	/** Called every server tick for every standing pet. */
	public static void tick(Mob mob) {
		if (!(mob.level() instanceof ServerLevel level) || mob.tickCount % 20 != 0) {
			return;
		}
		PetData data = Pets.get(mob);
		ServerPlayer owner = data == null ? null : level.getServer().getPlayerList().getPlayer(data.owner());
		if (owner == null) {
			return;
		}
		if (mob instanceof AbstractHorse horse && !horse.isTamed()) {
			horse.tameWithName(owner);
		}
		// Cats, parrots and wolves: tamed by the owner, so they trust them (untamed cats run from players).
		if (mob instanceof TamableAnimal tamable && !tamable.isTame()) {
			tamable.tame(owner);
		}
	}

	/** Moves an item on the ground into a player's inventory (what does not fit stays on the ground). */
	public static void giveTo(ServerPlayer player, ItemEntity item) {
		ItemStack stack = item.getItem();
		int before = stack.getCount();
		ItemStack copy = stack.copy();
		player.getInventory().add(copy);
		int taken = before - copy.getCount();
		if (taken <= 0) {
			return;
		}
		player.take(item, taken);
		if (copy.isEmpty()) {
			item.discard();
		} else {
			item.setItem(copy);
		}
		player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F, 1.6F);
	}
}
