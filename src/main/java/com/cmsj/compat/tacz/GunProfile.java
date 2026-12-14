package com.cmsj.compat.tacz;

import java.util.Locale;

/**
 * How a pet fights with each type of TACZ gun: bullets per burst at level 1 and at level 30, how long it waits between
 * bursts compared with a rifle, from how far it shoots, and whether it takes aim before pulling the trigger.
 */
public enum GunProfile {
	PISTOL(1, 3, 0.6F, 20.0, false),
	SMG(2, 7, 0.6F, 18.0, false),
	RIFLE(1, 5, 1.0F, 28.0, false),
	DMR(1, 2, 1.0F, 36.0, true),
	SNIPER(1, 1, 1.8F, 48.0, true),
	SHOTGUN(1, 2, 1.8F, 8.0, false),
	MG(3, 12, 1.8F, 28.0, false),
	/** Rocket and grenade launchers: never free ammunition, never near friends. */
	RPG(1, 1, 4.0F, 32.0, true);

	public final int burstAtLevelOne;
	public final int burstAtTopLevel;
	public final float pause;
	public final double range;
	public final boolean takesAim;

	GunProfile(int burstAtLevelOne, int burstAtTopLevel, float pause, double range, boolean takesAim) {
		this.burstAtLevelOne = burstAtLevelOne;
		this.burstAtTopLevel = burstAtTopLevel;
		this.pause = pause;
		this.range = range;
		this.takesAim = takesAim;
	}

	/** The profile of a TACZ gun type name; a gun pack's own types count as rifles. */
	public static GunProfile of(String type) {
		try {
			return valueOf(type.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return RIFLE;
		}
	}
}
