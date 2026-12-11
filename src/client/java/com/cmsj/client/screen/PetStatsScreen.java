package com.cmsj.client.screen;

import com.cmsj.Cmsj_pets;
import com.cmsj.item.ModItems;
import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetSkillPayload;
import com.cmsj.pet.skill.PetStatsReport.Section;
import com.cmsj.pet.skill.PetStatsReport;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * The attributes tab of a pet: its real health, damage, armor and speed, what its levels and skills added, and the
 * effects its hits carry. The server works the numbers out ({@link PetStatsReport}); this screen only lists them.
 */
public class PetStatsScreen extends Screen {
	private static final Identifier BACKGROUND = Cmsj_pets.id("textures/gui/stats.png");
	private static final Identifier ROW_HOVER = Cmsj_pets.id("pet/row_hover");
	private static final Identifier ROW_SELECTED = Cmsj_pets.id("pet/row_selected");
	private static final int WIDTH = 320;
	private static final int HEIGHT = 236;
	private static final int INK = 0xFF4A2E1A;
	private static final int INK_SOFT = 0xFF8A6A4A;
	private static final int LIGHT = 0xFFF3E3C3;
	private static final int VALUE = 0xFF2F6B2A;

	private static final int NAV_X = 12;
	private static final int NAV_Y = 38;
	private static final int NAV_W = 110;
	private static final int NAV_H = 18;
	private static final int LIST_X = 145;
	private static final int LIST_W = 158;
	private static final int LIST_Y = 44;
	private static final int ROW_H = 14;
	private static final int VISIBLE_ROWS = 12;
	private static final int REFRESH_TICKS = 20;

	private final Mob pet;
	private List<PetStatsReport.Entry> entries = List.of();
	private int leftPos;
	private int topPos;
	private int scroll;
	private int ticks;
	/** Kept between openings. */
	private static Section section = Section.GENERAL;

	public PetStatsScreen(Mob pet) {
		super(Component.translatable("screen.cmsj_pets.stats"));
		this.pet = pet;
	}

	/** Opens the tab for {@code pet} and asks the server for its numbers. */
	public static void open(net.minecraft.client.Minecraft minecraft, Mob pet) {
		minecraft.gui.setScreen(new PetStatsScreen(pet));
		ClientPlayNetworking.send(new PetSkillPayload(pet.getId(), PetSkillPayload.Action.OPEN_STATS, ""));
	}

	public int petId() {
		return pet.getId();
	}

	/** New numbers from the server. */
	public void setEntries(List<PetStatsReport.Entry> newEntries) {
		entries = List.copyOf(newEntries);
		if (sections().stream().noneMatch(s -> s == section) && !sections().isEmpty()) {
			section = sections().getFirst();
		}
		scroll = Math.clamp(scroll, 0, Math.max(0, rows().size() - VISIBLE_ROWS));
	}

	private List<Section> sections() {
		List<Section> list = new ArrayList<>();
		for (Section candidate : Section.values()) {
			if (entries.stream().anyMatch(e -> e.section() == candidate)) {
				list.add(candidate);
			}
		}
		return list;
	}

	private List<PetStatsReport.Entry> rows() {
		return entries.stream().filter(e -> e.section() == section).toList();
	}

	@Override
	protected void init() {
		leftPos = (width - WIDTH) / 2;
		topPos = (height - HEIGHT) / 2;
		addRenderableWidget(new PetTabButton(leftPos - 25, topPos + 8, new ItemStack(ModItems.COLLAR),
				Component.translatable("container.cmsj_pets.pet.tab.status"), false,
				() -> ClientPlayNetworking.send(new PetSkillPayload(pet.getId(), PetSkillPayload.Action.OPEN_STATUS, ""))));
		addRenderableWidget(new PetTabButton(leftPos - 25, topPos + 38, new ItemStack(Items.ENCHANTED_BOOK),
				Component.translatable("container.cmsj_pets.pet.skills"), false, () -> minecraft.gui.setScreen(new PetSkillsScreen(pet))));
		addRenderableWidget(new PetTabButton(leftPos - 25, topPos + 68, new ItemStack(Items.SPYGLASS),
				Component.translatable("container.cmsj_pets.pet.stats"), true, () -> {
		}));
	}

	@Override
	public void tick() {
		super.tick();
		if (!pet.isAlive() || pet.isRemoved() || Pets.get(pet) == null
				|| (minecraft.player != null && minecraft.player.distanceToSqr(pet) > 16.0 * 16.0)) {
			onClose();
			return;
		}
		if (++ticks % REFRESH_TICKS == 0) {
			ClientPlayNetworking.send(new PetSkillPayload(pet.getId(), PetSkillPayload.Action.OPEN_STATS, ""));
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ---------------------------------------------------------------- input

	private int navAt(double mouseX, double mouseY) {
		double x = mouseX - leftPos - NAV_X;
		double y = mouseY - topPos - NAV_Y;
		int index = (int) (y / NAV_H);
		return x >= 0 && x < NAV_W && y >= 0 && index < sections().size() ? index : -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		int index = navAt(event.x(), event.y());
		if (index >= 0) {
			section = sections().get(index);
			scroll = 0;
			AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (mouseX >= leftPos + LIST_X - 4 && mouseX < leftPos + WIDTH - 8 && mouseY >= topPos + 24 && mouseY < topPos + HEIGHT - 8) {
			scroll = Math.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, rows().size() - VISIBLE_ROWS));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	// ---------------------------------------------------------------- drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		graphics.blit(GuiPipeline.TEXTURED, BACKGROUND, leftPos, topPos, 0.0F, 0.0F, WIDTH, HEIGHT, 512, 256);
		int size = (int) Math.min(26.0F, 44.0F / Math.max(pet.getBbHeight(), pet.getBbWidth()));
		EntityPortraitWidget.extractEntityInInventoryFollowsMouse(graphics, leftPos + 40, topPos + 150, leftPos + 95, topPos + 222,
				size, 0.0625F, pet);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		graphics.text(font, title, leftPos + 12, topPos + 9, LIGHT, false);
		graphics.text(font, clip(pet.getDisplayName().getString(), NAV_W), leftPos + NAV_X, topPos + 26, INK, false);

		List<Section> sections = sections();
		int hovered = navAt(mouseX, mouseY);
		for (int i = 0; i < sections.size(); i++) {
			int y = topPos + NAV_Y + i * NAV_H;
			if (sections.get(i) == section) {
				graphics.blitSprite(GuiPipeline.TEXTURED, ROW_SELECTED, leftPos + NAV_X, y, NAV_W, NAV_H - 1);
			} else if (i == hovered) {
				graphics.blitSprite(GuiPipeline.TEXTURED, ROW_HOVER, leftPos + NAV_X, y, NAV_W, NAV_H - 1);
			}
			graphics.text(font, sectionName(sections.get(i)), leftPos + NAV_X + 6, y + 5, INK, false);
		}

		graphics.text(font, sectionName(section).copy().withStyle(ChatFormatting.BOLD), leftPos + LIST_X, topPos + 29, INK, false);
		List<PetStatsReport.Entry> rows = rows();
		if (rows.isEmpty()) {
			graphics.text(font, Component.translatable("screen.cmsj_pets.stats.empty"), leftPos + LIST_X, topPos + LIST_Y + 4, INK_SOFT, false);
		}
		for (int row = 0; row < VISIBLE_ROWS && scroll + row < rows.size(); row++) {
			PetStatsReport.Entry entry = rows.get(scroll + row);
			int y = topPos + LIST_Y + row * ROW_H;
			String value = entry.value().getString();
			int valueW = font.width(value);
			graphics.text(font, clip(entry.label().getString(), LIST_W - valueW - 6), leftPos + LIST_X, y + 3, INK, false);
			graphics.text(font, value, leftPos + LIST_X + LIST_W - valueW, y + 3, VALUE, false);
			graphics.fill(leftPos + LIST_X, y + ROW_H - 1, leftPos + LIST_X + LIST_W, y + ROW_H, 0x30806040);
		}
		if (rows.size() > VISIBLE_ROWS) {
			int trackX = leftPos + LIST_X + LIST_W + 2;
			int trackH = VISIBLE_ROWS * ROW_H;
			graphics.fill(trackX, topPos + LIST_Y, trackX + 3, topPos + LIST_Y + trackH, 0xFFB09870);
			int thumbH = Math.max(10, trackH * VISIBLE_ROWS / rows.size());
			int thumbY = topPos + LIST_Y + (trackH - thumbH) * scroll / Math.max(1, rows.size() - VISIBLE_ROWS);
			graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, 0xFF6B4226);
		}
		super.extractRenderState(graphics);
	}

	private static Component sectionName(Section section) {
		return Component.translatable("screen.cmsj_pets.stats.section." + section.key());
	}

	private String clip(String text, int room) {
		if (font.width(text) <= room) {
			return text;
		}
		return font.plainSubstrByWidth(text, room - font.width("...")) + "...";
	}
}
