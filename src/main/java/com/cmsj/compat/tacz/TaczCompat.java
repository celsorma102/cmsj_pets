package com.cmsj.compat.tacz;

import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;

/** The optional TACZ integration. Everything that names a TACZ class is only reached when TACZ is installed. */
public final class TaczCompat {
	private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("tacz");

	private TaczCompat() {
	}

	public static void init() {
		if (LOADED) {
			Events.register();
		}
	}

	public static void addGoal(Mob pet, GoalSelector goals) {
		if (LOADED) {
			goals.addGoal(1, new TaczGunGoal(pet));
		}
	}

	/** True when the pet fights with a gun, so its vanilla AI should leave the fight alone. */
	public static boolean holdsGun(Mob pet) {
		return LOADED && TaczGunGoal.holdsGun(pet);
	}

	private static final class Events {
		static void register() {
			EntityHurtByGunEvent.PRE.register(event -> {
				if (event.getAttacker() != null) {
					event.setBaseAmount(event.getBaseAmount() * TaczBonus.damage(event.getAttacker()));
				}
			});
		}
	}
}
