package com.cmsj.client.jei;

import com.cmsj.Cmsj_pets;
import com.cmsj.client.screen.PetScreen;
import com.cmsj.item.ModItems;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.kind.PetKindRegistry;
import com.cmsj.pet.kind.sustenance.SustenanceKind;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI integration, loaded only when JEI is installed (the {@code jei_mod_plugin} entrypoint): an information page on
 * each collar, the "pet production" category and room for the tabs of the pet menu. The collar recipes are ordinary
 * crafting recipes, so JEI shows them on its own.
 */
public class CmsjPetsJeiPlugin implements IModPlugin {
	@Override
	public Identifier getPluginUid() {
		return Cmsj_pets.id("jei");
	}

	@Override
	public void registerCategories(IRecipeCategoryRegistration registration) {
		registration.addRecipeCategories(new PetProductionCategory(registration.getJeiHelpers().getGuiHelper()));
	}

	@Override
	public void registerRecipes(IRecipeRegistration registration) {
		registration.addRecipes(PetProductionCategory.TYPE, productions());
		collarInfo(registration, new ItemStack(ModItems.COLLAR), "leather");
		collarInfo(registration, new ItemStack(ModItems.IRON_COLLAR), "iron");
		collarInfo(registration, new ItemStack(ModItems.DIAMOND_COLLAR), "diamond");
		collarInfo(registration, new ItemStack(ModItems.NETHERITE_COLLAR), "netherite");
	}

	private static void collarInfo(IRecipeRegistration registration, ItemStack collar, String tier) {
		registration.addIngredientInfo(collar, VanillaTypes.ITEM_STACK, Component.translatable("jei.cmsj_pets.collar." + tier),
				Component.translatable("jei.cmsj_pets.collar.capture"));
	}

	/** One entry per sustenance pet, asked of its kind with a mob that is never added to the world. */
	private static List<PetProduction> productions() {
		List<PetProduction> list = new ArrayList<>();
		var level = Minecraft.getInstance().level;
		if (level == null) {
			return list;
		}
		for (Holder<EntityType<?>> holder : BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(PetCategory.PASSIVE)) {
			EntityType<?> type = holder.value();
			PetKind kind = PetKindRegistry.of(type);
			Entity sample = type.create(level, EntitySpawnReason.LOAD);
			if (!(kind instanceof SustenanceKind sustenance) || !(sample instanceof Mob mob)) {
				continue;
			}
			ItemStack egg = SpawnEggItem.byId(type).map(ItemStack::new).orElseGet(() -> new ItemStack(ModItems.COLLAR));
			// A frog's rare product depends on where it grew up: show all three.
			List<ItemStack> rare = type == EntityTypes.FROG
					? List.of(new ItemStack(Items.OCHRE_FROGLIGHT), new ItemStack(Items.PEARLESCENT_FROGLIGHT), new ItemStack(Items.VERDANT_FROGLIGHT))
					: List.of(sustenance.rare(mob));
			list.add(new PetProduction(type, egg, sustenance.common(mob), rare));
		}
		return list;
	}

	@Override
	public void registerGuiHandlers(IGuiHandlerRegistration registration) {
		// The tabs hang outside the pet menu, to its left: JEI keeps its panels off them.
		registration.addGuiContainerHandler(PetScreen.class, new IGuiContainerHandler<PetScreen>() {
			@Override
			public List<Rect2i> getGuiExtraAreas(PetScreen screen) {
				return List.of(screen.tabArea());
			}
		});
	}
}
