package com.cmsj.item;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;

/** How strong a collar is: each one captures the mobs its own tier and every lower tier asks for. */
public enum CollarTier implements StringRepresentable {
	LEATHER("leather"),
	IRON("iron"),
	DIAMOND("diamond"),
	NETHERITE("netherite");

	public static final Codec<CollarTier> CODEC = StringRepresentable.fromEnum(CollarTier::values);

	private final String name;

	CollarTier(String name) {
		this.name = name;
	}

	public boolean captures(CollarTier needed) {
		return ordinal() >= needed.ordinal();
	}

	/** The item of this tier. */
	public Item item() {
		return switch (this) {
			case LEATHER -> ModItems.COLLAR;
			case IRON -> ModItems.IRON_COLLAR;
			case DIAMOND -> ModItems.DIAMOND_COLLAR;
			case NETHERITE -> ModItems.NETHERITE_COLLAR;
		};
	}

	@Override
	public String getSerializedName() {
		return name;
	}
}
