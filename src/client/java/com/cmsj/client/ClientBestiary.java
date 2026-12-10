package com.cmsj.client;

import com.cmsj.pet.bestiary.BestiaryEntry;

import java.util.List;

/** The last bestiary the server sent. */
public final class ClientBestiary {
	private static List<BestiaryEntry> entries = List.of();
	private static int weakenedPercent = 50;

	private ClientBestiary() {
	}

	public static List<BestiaryEntry> entries() {
		return entries;
	}

	public static int weakenedPercent() {
		return weakenedPercent;
	}

	public static void set(List<BestiaryEntry> newEntries, int newWeakenedPercent) {
		entries = List.copyOf(newEntries);
		weakenedPercent = newWeakenedPercent;
	}

	public static long unlocked() {
		return entries.stream().filter(BestiaryEntry::unlocked).count();
	}
}
