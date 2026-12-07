package com.cmsj.client;

import com.cmsj.pet.PetCategory;
import com.cmsj.pet.roster.RosterEntry;

import java.util.List;

/** The last roster the server sent. */
public final class ClientRoster {
	private static List<RosterEntry> entries = List.of();
	private static List<Integer> limits = List.of();

	private ClientRoster() {
	}

	public static List<RosterEntry> entries() {
		return entries;
	}

	public static void set(List<RosterEntry> newEntries, List<Integer> newLimits) {
		entries = List.copyOf(newEntries);
		limits = List.copyOf(newLimits);
	}

	/** The server's limit of pets of this category in the world. */
	public static int maxActive(PetCategory category) {
		int index = category.ordinal() * 2;
		return index < limits.size() ? limits.get(index) : category.maxActive();
	}

	/** The server's limit of owned pets of this category. */
	public static int maxTotal(PetCategory category) {
		int index = category.ordinal() * 2 + 1;
		return index < limits.size() ? limits.get(index) : category.maxTotal();
	}
}
