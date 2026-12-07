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

import java.util.function.BooleanSupplier;

/** 20x20 leather button with a 16x16 icon; gold rim while {@code selected} is true. */
public class PetIconButton extends AbstractButton {
	private static final Identifier BUTTON = Cmsj_pets.id("pet/button");
	private static final Identifier BUTTON_HOVER = Cmsj_pets.id("pet/button_hover");
	private static final Identifier BUTTON_SELECTED = Cmsj_pets.id("pet/button_selected");

	private final Identifier icon;
	private final BooleanSupplier selected;
	private final Runnable onPress;

	public PetIconButton(int x, int y, Identifier icon, Component label, Component tooltip, BooleanSupplier selected, Runnable onPress) {
		super(x, y, 20, 20, label);
		this.icon = icon;
		this.selected = selected;
		this.onPress = onPress;
		setTooltip(Tooltip.create(label.copy().append("\n").append(tooltip)));
	}

	@Override
	public void onPress(InputWithModifiers input) {
		if (!selected.getAsBoolean()) {
			onPress.run();
		}
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		boolean isSelected = selected.getAsBoolean();
		Identifier face = isSelected ? BUTTON_SELECTED : isHoveredOrFocused() ? BUTTON_HOVER : BUTTON;
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, face, getX(), getY(), 20, 20);
		int pressed = isSelected ? 1 : 0;
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, icon, getX() + 2, getY() + 2 + pressed, 16, 16);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
