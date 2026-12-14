package com.cmsj.compat.tacz;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The optional TACZ integration. Everything that names a TACZ class is only reached when TACZ is installed and has
 * what the mod uses. Another port or version that differs turns the guns off with a warning instead of crashing.
 */
public final class TaczCompat {
	private static final Logger LOGGER = LoggerFactory.getLogger("cmsj_pets");
	/** The TACZ port this was built and tested against. */
	private static final String TESTED = "1.2.0+fabric.26.4.R1";
	private static final String TACZ = "com.tacz.guns.";

	private static volatile boolean enabled;
	private static Guns guns;

	private TaczCompat() {
	}

	public static void init() {
		var tacz = FabricLoader.getInstance().getModContainer("tacz");
		if (tacz.isEmpty()) {
			return;
		}
		String version = tacz.get().getMetadata().getVersion().getFriendlyString();
		List<String> missing = missingApi();
		if (!missing.isEmpty()) {
			LOGGER.warn("Pets will not use guns: TACZ {} lacks what this mod uses ({}). Tested with {}", version, missing, TESTED);
			return;
		}
		try {
			guns = (Guns) Class.forName("com.cmsj.compat.tacz.TaczGuns").getDeclaredConstructor().newInstance();
			guns.register();
			enabled = true;
		} catch (ClassNotFoundException e) {
			LOGGER.warn("Pets will not use guns: this build of CMSJ Pets was made without TACZ support");
			return;
		} catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
			disable(e);
			return;
		}
		if (!version.equals(TESTED)) {
			LOGGER.warn("TACZ {} was not tested with CMSJ Pets (tested: {})", version, TESTED);
		}
		// The two skeleton bonuses that patch TACZ's insides; the mixins skip themselves when these changed.
		if (!has("entity.shooter.LivingEntityAmmoCheck", "needCheckAmmo") || !has("item.ModernKineticGunItem", "doBulletSpread")) {
			LOGGER.warn("TACZ {}: the free ammunition or the steadier aim of pet skeletons may not work", version);
		}
	}

	/** What the goal and the events call, looked up without linking against it. */
	private static List<String> missingApi() {
		List<String> missing = new ArrayList<>();
		String[][] methods = {
				{"api.entity.IGunOperator", "fromLivingEntity", "draw", "shoot", "aim", "bolt", "reload", "getDataHolder"},
				{"api.entity.ShootResult"},
				{"api.item.IGun", "getIGunOrNull", "getGunId"},
				{"api.TimelessAPI", "getCommonGunIndex"},
				{"resource.index.CommonGunIndex", "getType"},
				{"api.event.common.EntityHurtByGunEvent", "getAttacker", "getBaseAmount"},
				{"entity.shooter.ShooterDataHolder"},
		};
		for (String[] entry : methods) {
			for (int i = entry.length == 1 ? 0 : 1; i < entry.length; i++) {
				if (!has(entry[0], entry.length == 1 ? null : entry[i])) {
					missing.add(entry.length == 1 ? entry[0] : entry[0] + "." + entry[i]);
				}
			}
		}
		return missing;
	}

	/** True when the TACZ class exists and, if {@code method} is given, declares or inherits a method of that name. */
	private static boolean has(String name, String method) {
		try {
			Class<?> type = Class.forName(TACZ + name, false, TaczCompat.class.getClassLoader());
			return method == null || Arrays.stream(type.getDeclaredMethods()).anyMatch(m -> m.getName().equals(method))
					|| Arrays.stream(type.getMethods()).anyMatch(m -> m.getName().equals(method));
		} catch (ClassNotFoundException | LinkageError e) {
			return false;
		}
	}

	/** Something in TACZ did not behave as expected: no more guns until the game restarts. */
	static void disable(Throwable cause) {
		enabled = false;
		LOGGER.error("Pets stopped using TACZ guns after an error; is this TACZ version supported? Tested: {}", TESTED, cause);
	}

	static boolean enabled() {
		return enabled;
	}

	public static void addGoal(Mob pet, GoalSelector goals) {
		if (enabled) {
			guns.addGoal(pet, goals);
		}
	}

	/** True when the pet fights with a gun, so its vanilla AI should leave the fight alone. */
	public static boolean holdsGun(Mob pet) {
		if (!enabled) {
			return false;
		}
		try {
			return guns.holdsGun(pet);
		} catch (LinkageError | RuntimeException e) {
			disable(e);
			return false;
		}
	}

	/** The type of the gun the mob holds; a rifle when unknown. */
	static GunProfile profile(LivingEntity holder) {
		if (!enabled) {
			return GunProfile.RIFLE;
		}
		try {
			return guns.profile(holder);
		} catch (LinkageError | RuntimeException e) {
			disable(e);
			return GunProfile.RIFLE;
		}
	}

	/** Pet skeletons spend no ammunition, except with rocket and grenade launchers. */
	public static boolean freeAmmo(LivingEntity shooter) {
		return TaczBonus.marksman(shooter) && profile(shooter) != GunProfile.RPG;
	}

	/**
	 * The part compiled against TACZ. It is left out of a build made without the TACZ jar (see build.gradle), so it is
	 * only reached by name.
	 */
	interface Guns {
		void register();

		void addGoal(Mob pet, GoalSelector goals);

		boolean holdsGun(Mob pet);

		GunProfile profile(LivingEntity holder);
	}
}
