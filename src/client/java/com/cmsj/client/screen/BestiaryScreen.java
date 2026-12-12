package com.cmsj.client.screen;

import com.cmsj.Cmsj_pets;
import com.cmsj.client.ClientBestiary;
import com.cmsj.client.Cmsj_petsClient;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.bestiary.BestiaryEntry;
import com.cmsj.pet.kind.PetKindRegistry;
import com.cmsj.pet.roster.PetActionPayload;
import com.cmsj.pet.roster.PetActionPayload.Action;
import com.cmsj.pet.skill.SkillNode;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The bestiary: every mob that accepts a collar, each page hidden until the player defeats one of its kind.
 * Opened from the book tab of {@link PetsScreen}.
 */
public class BestiaryScreen extends Screen {
	private static final Identifier BACKGROUND = Cmsj_pets.id("textures/gui/pets.png");
	private static final Identifier ROW_HOVER = Cmsj_pets.id("pet/row_hover");
	private static final Identifier ROW_SELECTED = Cmsj_pets.id("pet/row_selected");
	private static final int WIDTH = 320;
	private static final int HEIGHT = 236;

	private static final int INK = 0xFF4A2E1A;
	private static final int INK_SOFT = 0xFF8A6A4A;
	private static final int LIGHT = 0xFFF3E3C3;
	private static final int GOLD = 0xFFF2C94C;
	private static final int UNIQUE = 0xFF8A4FBF;

	private static final int LIST_X = 12;
	private static final int LIST_Y = 26;
	private static final int ROW_W = 110;
	private static final int ROW_H = 18;
	private static final int VISIBLE_ROWS = 11;

	private static final int PAGE_X = 139;
	private static final int PAGE_W = 166;
	private static final int INFO_X = 189;
	private static final int INFO_W = 116;
	private static final int Y_CAPTURE = 100;
	private static final int Y_UNIQUES = 133;
	private static final int UNIQUE_H = 18;
	private static final int UNIQUE_TIER = 3;

	private int leftPos;
	private int topPos;
	private int scroll;
	/** Kept between openings. */
	private static @Nullable EntityType<?> selectedType;
	private final Map<EntityType<?>, LivingEntity> previews = new HashMap<>();

	public BestiaryScreen() {
		super(Component.translatable("screen.cmsj_pets.bestiary"));
	}

	private static Component tr(String key, Object... args) {
		return Component.translatable("screen.cmsj_pets.bestiary." + key, args);
	}

	@Override
	protected void init() {
		leftPos = (width - WIDTH) / 2;
		topPos = (height - HEIGHT) / 2;
		tab(PetCategory.COMBAT, 8, new ItemStack(Items.IRON_SWORD));
		tab(PetCategory.SUSTENANCE, 38, new ItemStack(Items.WHEAT));
		tab(PetCategory.MOUNT, 68, new ItemStack(Items.SADDLE));
		addRenderableWidget(new PetTabButton(leftPos - 25, topPos + 98, new ItemStack(Items.BOOK), tr("tab"), true, () -> {
		}));
		// Opening on a hidden page shows nothing: start on the first page found, if any.
		BestiaryEntry current = selected();
		if (current == null || !current.unlocked()) {
			ClientBestiary.entries().stream().filter(BestiaryEntry::unlocked).findFirst().ifPresent(entry -> {
				selectedType = entry.type();
				int index = ClientBestiary.entries().indexOf(entry);
				scroll = Math.max(0, index - VISIBLE_ROWS / 2);
			});
		}
		onBestiaryChanged();
	}

	private void tab(PetCategory tab, int y, ItemStack icon) {
		addRenderableWidget(new PetTabButton(leftPos - 25, topPos + y, icon,
				Component.translatable("screen.cmsj_pets.pets.tab." + tab.getSerializedName()), false, () -> {
			PetsScreen.openOn(tab);
			ClientPlayNetworking.send(PetActionPayload.of(Action.OPEN));
		}));
	}

	/** Called when a new bestiary arrives from the server. */
	public void onBestiaryChanged() {
		List<BestiaryEntry> list = ClientBestiary.entries();
		if (selected() == null && !list.isEmpty()) {
			selectedType = list.stream().filter(BestiaryEntry::unlocked).findFirst().orElse(list.getFirst()).type();
		}
		scroll = Math.clamp(scroll, 0, Math.max(0, list.size() - VISIBLE_ROWS));
	}

	private @Nullable BestiaryEntry selected() {
		for (BestiaryEntry entry : ClientBestiary.entries()) {
			if (entry.type() == selectedType) {
				return entry;
			}
		}
		return null;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ---------------------------------------------------------------- input

	private int rowAt(double mouseX, double mouseY) {
		double x = mouseX - leftPos - LIST_X;
		double y = mouseY - topPos - LIST_Y;
		if (x < 0 || x >= ROW_W || y < 0 || y >= VISIBLE_ROWS * ROW_H) {
			return -1;
		}
		int index = scroll + (int) (y / ROW_H);
		return index < ClientBestiary.entries().size() ? index : -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		int index = rowAt(event.x(), event.y());
		if (index >= 0) {
			selectedType = ClientBestiary.entries().get(index).type();
			AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (mouseX >= leftPos + 8 && mouseX < leftPos + 130 && mouseY >= topPos + 22 && mouseY < topPos + 229) {
			scroll = Math.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, ClientBestiary.entries().size() - VISIBLE_ROWS));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (Cmsj_petsClient.OPEN_PETS.matches(event)) {
			onClose();
			return true;
		}
		if (event.key() == InputConstants.KEY_UP || event.key() == InputConstants.KEY_DOWN) {
			move(event.key() == InputConstants.KEY_UP ? -1 : 1);
			return true;
		}
		return super.keyPressed(event);
	}

	private void move(int delta) {
		List<BestiaryEntry> list = ClientBestiary.entries();
		if (list.isEmpty()) {
			return;
		}
		int index = Math.max(0, list.indexOf(selected()));
		index = Math.clamp(index + delta, 0, list.size() - 1);
		selectedType = list.get(index).type();
		if (index < scroll) {
			scroll = index;
		} else if (index >= scroll + VISIBLE_ROWS) {
			scroll = index - VISIBLE_ROWS + 1;
		}
	}

	// ---------------------------------------------------------------- drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		graphics.blit(GuiPipeline.TEXTURED, BACKGROUND, leftPos, topPos, 0.0F, 0.0F, WIDTH, HEIGHT, 512, 256);
		BestiaryEntry entry = selected();
		LivingEntity preview = entry == null || !entry.unlocked() ? null : preview(entry.type());
		if (preview != null) {
			int size = (int) Math.min(26.0F, 44.0F / Math.max(preview.getBbHeight(), preview.getBbWidth()));
			EntityPortraitWidget.extractEntityInInventoryFollowsMouse(graphics, leftPos + 139, topPos + 28, leftPos + 184, topPos + 97,
					size, 0.0625F, preview);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		graphics.text(font, tr("tab"), leftPos + 12, topPos + 9, LIGHT, false);
		Component counter = tr("counter", ClientBestiary.unlocked(), ClientBestiary.entries().size());
		graphics.text(font, counter, leftPos + WIDTH - 12 - font.width(counter), topPos + 9, LIGHT, false);
		extractList(graphics, mouseX, mouseY);
		extractPage(graphics, mouseX, mouseY);
		super.extractRenderState(graphics);
	}

	private void extractList(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		List<BestiaryEntry> list = ClientBestiary.entries();
		int x0 = leftPos + LIST_X;
		int y0 = topPos + LIST_Y;
		int hovered = rowAt(mouseX, mouseY);
		for (int row = 0; row < VISIBLE_ROWS && scroll + row < list.size(); row++) {
			int index = scroll + row;
			BestiaryEntry entry = list.get(index);
			int y = y0 + row * ROW_H;
			if (entry.type() == selectedType) {
				graphics.blitSprite(GuiPipeline.TEXTURED, ROW_SELECTED, x0, y, ROW_W, ROW_H - 1);
			} else if (index == hovered) {
				graphics.blitSprite(GuiPipeline.TEXTURED, ROW_HOVER, x0, y, ROW_W, ROW_H - 1);
			}
			if (entry.unlocked()) {
				graphics.item(icon(entry.type()), x0 + 2, y);
				graphics.text(font, clip(entry.type().getDescription().getString(), ROW_W - 26), x0 + 21, y + 5, INK, false);
			} else {
				graphics.fill(x0 + 3, y + 1, x0 + 17, y + 15, 0xFF6B5440);
				graphics.centeredText(font, Component.literal("?"), x0 + 10, y + 4, LIGHT);
				graphics.text(font, "???", x0 + 21, y + 5, INK_SOFT, false);
			}
		}
		if (list.size() > VISIBLE_ROWS) {
			int trackX = x0 + ROW_W + 2;
			int trackH = VISIBLE_ROWS * ROW_H;
			graphics.fill(trackX, y0, trackX + 3, y0 + trackH, 0xFFB09870);
			int thumbH = Math.max(10, trackH * VISIBLE_ROWS / list.size());
			int thumbY = y0 + (trackH - thumbH) * scroll / Math.max(1, list.size() - VISIBLE_ROWS);
			graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, 0xFF6B4226);
		}
	}

	private void extractPage(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		BestiaryEntry entry = selected();
		if (entry == null) {
			return;
		}
		int x = leftPos + INFO_X;
		int y = topPos + 28;
		if (!entry.unlocked()) {
			graphics.centeredText(font, Component.literal("?"), leftPos + 161, topPos + 58, LIGHT);
			graphics.text(font, "???", x, y, INK, false);
			int line = y + 14;
			for (FormattedCharSequence text : font.split(tr("locked"), INFO_W)) {
				graphics.text(font, text, x, line, INK_SOFT, false);
				line += 10;
			}
			return;
		}

		EntityType<?> type = entry.type();
		PetCategory category = PetCategory.of(type);
		graphics.text(font, clip(type.getDescription().getString(), INFO_W), x, y, INK, false);
		graphics.text(font, clip(Component.translatable("screen.cmsj_pets.pets.tab." + category.getSerializedName()).getString(), INFO_W),
				x, y + 11, INK_SOFT, false);
		ItemStack collar = new ItemStack(entry.collar().item());
		graphics.item(collar, x, y + 24);
		graphics.text(font, clip(collar.getHoverName().getString(), INFO_W - 20), x + 19, y + 29, INK, false);
		graphics.text(font, tr("max_level", entry.maxLevel()), x, y + 46, INK_SOFT, false);

		int line = topPos + Y_CAPTURE;
		Component capture = Component.empty().append(Component.translatable("screen.cmsj_pets.bestiary.capture").withStyle(ChatFormatting.BOLD))
				.append(" ").append(captureText(entry));
		for (FormattedCharSequence text : font.split(capture, PAGE_W)) {
			if (line > topPos + 122) {
				break;
			}
			graphics.text(font, text, leftPos + PAGE_X, line, INK, false);
			line += 10;
		}

		graphics.text(font, Component.translatable("screen.cmsj_pets.bestiary.uniques").withStyle(ChatFormatting.BOLD), leftPos + PAGE_X, topPos + Y_UNIQUES, INK, false);
		List<SkillNode> uniques = uniques(type);
		for (int i = 0; i < uniques.size(); i++) {
			SkillNode node = uniques.get(i);
			int rowY = topPos + Y_UNIQUES + 12 + i * UNIQUE_H;
			graphics.item(new ItemStack(node.icon()), leftPos + PAGE_X, rowY);
			graphics.text(font, clip(Component.translatable(node.key()).getString(), PAGE_W - 20), leftPos + PAGE_X + 19, rowY + 5,
					UNIQUE, false);
			if (mouseX >= leftPos + PAGE_X && mouseX < leftPos + PAGE_X + PAGE_W && mouseY >= rowY && mouseY < rowY + UNIQUE_H - 1) {
				List<FormattedCharSequence> lines = new ArrayList<>();
				lines.add(Component.translatable(node.key()).withStyle(ChatFormatting.GOLD).getVisualOrderText());
				lines.addAll(font.split(Component.translatable(node.key() + ".desc", node.mainStat().format(node.value(1)))
						.withStyle(ChatFormatting.WHITE), 190));
				graphics.setTooltipForNextFrame(lines, mouseX, mouseY);
			}
		}
		if (uniques.isEmpty()) {
			graphics.text(font, tr("no_uniques"), leftPos + PAGE_X, topPos + Y_UNIQUES + 16, INK_SOFT, false);
		}
		graphics.text(font, clip(tr("hint").getString(), PAGE_W), leftPos + PAGE_X, topPos + 211, INK_SOFT, false);
	}

	private Component captureText(BestiaryEntry entry) {
		BestiaryEntry.Capture capture = entry.capture();
		return capture == BestiaryEntry.Capture.WEAKENED
				? tr("capture." + capture.key(), ClientBestiary.weakenedPercent())
				: tr("capture." + capture.key());
	}

	/** The mob's unique skills: the last tier of its tree. */
	public static List<SkillNode> uniques(EntityType<?> type) {
		return PetKindRegistry.tree(type).nodes().stream().filter(node -> node.tier() == UNIQUE_TIER && !node.effects().isEmpty()).toList();
	}

	private String clip(String text, int room) {
		if (font.width(text) <= room) {
			return text;
		}
		return font.plainSubstrByWidth(text, room - font.width("...")) + "...";
	}

	private static ItemStack icon(EntityType<?> type) {
		return SpawnEggItem.byId(type).map(ItemStack::new).orElseGet(() -> new ItemStack(Items.BOOK));
	}

	private @Nullable LivingEntity preview(EntityType<?> type) {
		if (minecraft.level == null) {
			return null;
		}
		return previews.computeIfAbsent(type, t -> {
			if (t.create(minecraft.level, EntitySpawnReason.LOAD) instanceof LivingEntity living) {
				living.setId(-2000 - previews.size());
				return living;
			}
			return null;
		});
	}
}
