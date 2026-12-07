package com.cmsj.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** The thin gold experience bar of the pet screens. */
final class XpBar {
	static final int LEVEL_COLOR = 0xFF8A5A10;
	private static final int FRAME = 0xFF2A1A0E;
	private static final int EMPTY = 0xFF4A3420;
	private static final int FILL = 0xFFF2C94C;
	private static final int FILL_SHADE = 0xFFA87818;

	private XpBar() {
	}

	/** A 4 pixel tall bar; full at the max level ({@code needed} 0). */
	static void extract(GuiGraphicsExtractor graphics, int x, int y, int width, float xp, float needed) {
		graphics.fill(x, y, x + width, y + 4, FRAME);
		graphics.fill(x + 1, y + 1, x + width - 1, y + 3, EMPTY);
		float fraction = needed <= 0.0F ? 1.0F : Math.clamp(xp / needed, 0.0F, 1.0F);
		int filled = Math.round((width - 2) * fraction);
		if (filled > 0) {
			graphics.fill(x + 1, y + 1, x + 1 + filled, y + 2, FILL);
			graphics.fill(x + 1, y + 2, x + 1 + filled, y + 3, FILL_SHADE);
		}
	}

	static Component tooltip(int level, float xp, float needed) {
		if (needed <= 0.0F) {
			return Component.translatable("container.cmsj_pets.pet.xp.max", level);
		}
		return Component.translatable("container.cmsj_pets.pet.xp", level, (int) Math.floor(xp), Math.round(needed));
	}
}
