package com.cmsj.pet.skill;

import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetConfig;
import net.minecraft.world.entity.Mob;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Cooldowns of the pets' abilities, kept on the pet itself ({@link PetAttachments#COOLDOWNS}): saved with the pet, so
 * neither a server restart nor storing and summoning the pet gets an ability back early. Times are game times, which
 * keep counting while the pet is stored.
 */
public final class PetCooldowns {
	/** Key of the shared Undying / Last spark cooldown (see PetAbilities). */
	public static final String SAVE = "save";

	private PetCooldowns() {
	}

	private static String key(PetStat stat) {
		return stat.name().toLowerCase(Locale.ROOT);
	}

	public static boolean has(Mob pet, PetStat stat) {
		return PetSkills.stat(pet, stat) > 0.0F;
	}

	public static boolean ready(Mob pet, String key) {
		Long readyAt = pet.getAttachedOrElse(PetAttachments.COOLDOWNS, Map.of()).get(key);
		return readyAt == null || pet.level().getGameTime() >= readyAt;
	}

	public static boolean ready(Mob pet, PetStat stat) {
		return ready(pet, key(stat));
	}

	/** Ticks until the ability is ready again (0 when it is). */
	public static long ticksLeft(Mob pet, PetStat stat) {
		Long readyAt = pet.getAttachedOrElse(PetAttachments.COOLDOWNS, Map.of()).get(key(stat));
		return readyAt == null ? 0L : Math.max(0L, readyAt - pet.level().getGameTime());
	}

	/** Starts a cooldown of {@code ticks}, scaled by the config's cooldown multiplier. */
	public static void start(Mob pet, String key, int ticks) {
		long now = pet.level().getGameTime();
		Map<String, Long> cooldowns = new HashMap<>(pet.getAttachedOrElse(PetAttachments.COOLDOWNS, Map.of()));
		cooldowns.values().removeIf(readyAt -> readyAt <= now);
		cooldowns.put(key, now + PetConfig.cooldown(ticks));
		pet.setAttached(PetAttachments.COOLDOWNS, Map.copyOf(cooldowns));
	}

	public static void start(Mob pet, PetStat stat, int ticks) {
		start(pet, key(stat), ticks);
	}

	/** Has the skill and it is ready: uses it (starts the cooldown) and returns true. */
	public static boolean use(Mob pet, PetStat stat, int ticks) {
		if (has(pet, stat) && ready(pet, stat)) {
			start(pet, stat, ticks);
			return true;
		}
		return false;
	}

	/** Forgets every cooldown of a pet (tests). */
	public static void reset(Mob pet) {
		pet.removeAttached(PetAttachments.COOLDOWNS);
	}
}
