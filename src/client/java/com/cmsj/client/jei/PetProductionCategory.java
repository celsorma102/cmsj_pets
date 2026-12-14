package com.cmsj.client.jei;

import com.cmsj.Cmsj_pets;
import com.cmsj.item.ModItems;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** "Pet production": looking up an item shows which pet makes it; looking up a pet's egg shows what it makes. */
public class PetProductionCategory extends AbstractRecipeCategory<PetProduction> {
	public static final IRecipeType<PetProduction> TYPE = IRecipeType.create(Cmsj_pets.id("production"), PetProduction.class);
	private static final int WIDTH = 160;
	private static final int HEIGHT = 34;
	private static final int NAME_X = 26;
	private static final int NAME_W = 80;

	public PetProductionCategory(IGuiHelper guiHelper) {
		super(TYPE, Component.translatable("jei.cmsj_pets.production"), guiHelper.createDrawableItemStack(new ItemStack(ModItems.COLLAR)), WIDTH, HEIGHT);
	}

	@Override
	public void setRecipe(IRecipeLayoutBuilder builder, PetProduction recipe, IFocusGroup focuses) {
		builder.addInputSlot(4, 9).setStandardSlotBackground().add(recipe.egg());
		builder.addOutputSlot(114, 9).setStandardSlotBackground().add(recipe.common())
				.addRichTooltipCallback((slot, tooltip) -> tooltip.add(Component.translatable("jei.cmsj_pets.production.common")));
		builder.addOutputSlot(138, 9).setStandardSlotBackground().addItemStacks(recipe.rare())
				.addRichTooltipCallback((slot, tooltip) -> tooltip.add(Component.translatable("jei.cmsj_pets.production.rare")));
	}

	@Override
	public void draw(PetProduction recipe, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
		Font font = Minecraft.getInstance().font;
		String name = recipe.name().getString();
		if (font.width(name) > NAME_W) {
			name = font.plainSubstrByWidth(name, NAME_W - font.width("...")) + "...";
		}
		graphics.text(font, name, NAME_X, 13, 0xFF404040, false);
	}
}
