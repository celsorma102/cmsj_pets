package com.cmsj.pet;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** What the owner told the pet to do. */
public enum PetOrder implements StringRepresentable {
	FOLLOW("follow"),
	STAY("stay");

	public static final Codec<PetOrder> CODEC = StringRepresentable.fromEnum(PetOrder::values);

	private final String name;

	PetOrder(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return name;
	}

	public PetOrder next() {
		return this == FOLLOW ? STAY : FOLLOW;
	}
}
