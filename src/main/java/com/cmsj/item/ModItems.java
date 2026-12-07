package com.cmsj.item;

import com.cmsj.Cmsj_pets;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

import java.util.function.Function;

public final class ModItems {
	/** Bonds a mob to the player. Capture logic lives in {@link com.cmsj.pet.PetInteractions}; the tier says which mobs. */
	public static final Item COLLAR = register("collar", properties -> new CollarItem(CollarTier.LEATHER, properties), new Item.Properties().stacksTo(16));
	public static final Item IRON_COLLAR = register("iron_collar", properties -> new CollarItem(CollarTier.IRON, properties), new Item.Properties().stacksTo(16));
	public static final Item DIAMOND_COLLAR = register("diamond_collar", properties -> new CollarItem(CollarTier.DIAMOND, properties), new Item.Properties().stacksTo(16));
	public static final Item NETHERITE_COLLAR = register("netherite_collar", properties -> new CollarItem(CollarTier.NETHERITE, properties),
			new Item.Properties().stacksTo(16).fireResistant());

	private ModItems() {
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Cmsj_pets.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void init() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
			output.accept(COLLAR);
			output.accept(IRON_COLLAR);
			output.accept(DIAMOND_COLLAR);
			output.accept(NETHERITE_COLLAR);
		});
	}
}
