package com.cmsj.pet;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** How eagerly the pet picks fights. */
public enum PetStance implements StringRepresentable {
	/** Never attacks, not even when hit. */
	PASSIVE("passive"),
	/** Attacks whoever hurts the owner or the pet, and whatever the owner attacks. */
	DEFENSIVE("defensive"),
	/** Defensive, and also hunts hostile mobs nearby. */
	AGGRESSIVE("aggressive");

	public static final Codec<PetStance> CODEC = StringRepresentable.fromEnum(PetStance::values);

	private final String name;

	PetStance(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return name;
	}
}
