package com.cmsj.client.screen;

import com.cmsj.Cmsj_pets;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** A 28x28 tab on the left side of the window, showing an item as its icon. */
public class PetTabButton extends AbstractButton {
	private static final Identifier TAB = Cmsj_pets.id("pet/tab");
	private static final Identifier TAB_SELECTED = Cmsj_pets.id("pet/tab_selected");

	private final ItemStack icon;
	private final boolean selected;
	private final Runnable onPress;

	public PetTabButton(int x, int y, ItemStack icon, Component label, boolean selected, Runnable onPress) {
		super(x, y, 28, 28, label);
		this.icon = icon;
		this.selected = selected;
		this.onPress = onPress;
		setTooltip(Tooltip.create(label));
	}

	@Override
	public void onPress(InputWithModifiers input) {
		onPress.run();
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, selected ? TAB_SELECTED : TAB, getX(), getY(), 28, 28);
		graphics.item(icon, getX() + (selected ? 5 : 6), getY() + 6);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
