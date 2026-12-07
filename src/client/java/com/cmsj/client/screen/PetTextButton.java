package com.cmsj.client.screen;

import com.cmsj.Cmsj_pets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

/** 20px tall leather button with a text label that may change while the screen is open. */
public class PetTextButton extends AbstractButton {
	private static final Identifier BUTTON = Cmsj_pets.id("pet/text_button");
	private static final Identifier BUTTON_HOVER = Cmsj_pets.id("pet/text_button_hover");
	private static final Identifier BUTTON_DISABLED = Cmsj_pets.id("pet/text_button_disabled");
	private static final Identifier BUTTON_DANGER = Cmsj_pets.id("pet/text_button_danger");

	private final Supplier<Component> label;
	private final Supplier<@Nullable Component> tooltip;
	private final Runnable onPress;
	private boolean danger;
	private @Nullable Component shownTooltip;

	public PetTextButton(int x, int y, int width, Supplier<Component> label, Supplier<@Nullable Component> tooltip, Runnable onPress) {
		super(x, y, width, 20, label.get());
		this.label = label;
		this.tooltip = tooltip;
		this.onPress = onPress;
	}

	/** Red face, for an action waiting for confirmation. */
	public void setDanger(boolean danger) {
		this.danger = danger;
	}

	@Override
	public void onPress(InputWithModifiers input) {
		onPress.run();
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		Component text = label.get();
		setMessage(text);
		Component wanted = tooltip.get();
		if (wanted != shownTooltip) {
			shownTooltip = wanted;
			setTooltip(wanted == null ? null : Tooltip.create(wanted));
		}

		Identifier face = !active ? BUTTON_DISABLED : danger ? BUTTON_DANGER : isHoveredOrFocused() ? BUTTON_HOVER : BUTTON;
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, face, getX(), getY(), width, height);
		var font = Minecraft.getInstance().font;
		int color = active ? 0xFFF3E3C3 : 0xFFB8A890;
		String shown = text.getString();
		if (font.width(shown) > width - 6) {
			shown = font.plainSubstrByWidth(shown, width - 12) + "...";
		}
		graphics.centeredText(font, shown, getX() + width / 2, getY() + (height - 8) / 2, color);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
