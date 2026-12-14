package com.cmsj.client.jei;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** What one sustenance pet makes, as JEI shows it: the pet (its spawn egg), the usual item and the rare one. */
public record PetProduction(EntityType<?> type, ItemStack egg, ItemStack common, List<ItemStack> rare) {
	public Component name() {
		return type.getDescription();
	}
}
