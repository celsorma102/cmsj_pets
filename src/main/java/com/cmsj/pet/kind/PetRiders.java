package com.cmsj.pet.kind;

import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.function.Predicate;

import static com.cmsj.pet.PetHelpers.teamPets;

/**
 * Pets riding other pets: a fighter steering a mount into the fight (a skeleton on a skeleton horse), or a fighter in
 * the back seat behind the owner (on a camel husk). Riders board on their own; the owner's empty hand on the mount
 * makes them get off.
 */
public final class PetRiders {
	public static final double BOARD_RANGE = 10.0;
	public static final int CHECK_EVERY = 20;

	private PetRiders() {
	}

	/**
	 * Jockey: while the owner isn't riding the mount, a fighting pet of the owner that matches {@code rider} gets on and
	 * steers it (to the owner, into fights). With {@code on} false, pet riders get off.
	 */
	public static void jockey(ServerLevel level, Mob mount, boolean on, Predicate<Mob> rider) {
		if ((mount.tickCount + mount.getId()) % CHECK_EVERY != 0) {
			return;
		}
		if (!on) {
			ejectPets(mount);
			return;
		}
		if (mount.isVehicle() || Pets.getOrder(mount) != PetOrder.FOLLOW) {
			return;
		}
		Mob candidate = candidate(level, mount, rider);
		if (candidate != null) {
			candidate.startRiding(mount, true, false);
		}
	}

	/**
	 * Pillion: while the owner rides the mount, a fighting pet of the owner that matches {@code rider} takes the free
	 * seat. With {@code on} false or the owner off, pet riders get off.
	 */
	public static void pillion(ServerLevel level, Mob mount, boolean on, Predicate<Mob> rider) {
		if ((mount.tickCount + mount.getId()) % CHECK_EVERY != 0) {
			return;
		}
		if (!on || PetMounts.ownerRiding(mount) == null) {
			ejectPets(mount);
			return;
		}
		if (hasPetRider(mount)) {
			return;
		}
		Mob candidate = candidate(level, mount, rider);
		if (candidate != null) {
			// Not forced: the mount's own seats decide (a camel has two).
			candidate.startRiding(mount, false, false);
		}
	}

	public static boolean hasPetRider(Mob mount) {
		return mount.getPassengers().stream().anyMatch(Pets::isPet);
	}

	public static void ejectPets(Mob mount) {
		for (Entity passenger : mount.getPassengers()) {
			if (Pets.isPet(passenger)) {
				passenger.stopRiding();
			}
		}
	}

	/** The nearest standing fighter of the owner, following and free, that matches {@code rider}. */
	private static @Nullable Mob candidate(ServerLevel level, Mob mount, Predicate<Mob> rider) {
		PetData data = Pets.get(mount);
		if (data == null) {
			return null;
		}
		return teamPets(level, data.owner(), mount, BOARD_RANGE).stream()
				.filter(pet -> pet != mount && rider.test(pet) && PetCategory.fights(pet) && Pets.getOrder(pet) == PetOrder.FOLLOW
						&& !pet.isPassenger() && !pet.isVehicle())
				.min(Comparator.comparingDouble(pet -> pet.distanceToSqr(mount)))
				.orElse(null);
	}
}
