package com.cmsj.client.screen;

import com.cmsj.Cmsj_pets;
import com.cmsj.client.ClientRoster;
import com.cmsj.client.Cmsj_petsClient;
import com.cmsj.item.ModItems;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.roster.PetActionPayload;
import com.cmsj.pet.roster.PetActionPayload.Action;
import com.cmsj.pet.roster.RosterEntry;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * "My pets": every pet of the player, active or stored, with what can be done to each.
 * Opened with the P key or by using the Collar in the air. Textures: {@code tools/gen_gui_textures.py}.
 */
public class PetsScreen extends Screen {
	private static final int WIDTH = 320;
	private static final int HEIGHT = 236;

	private static final Identifier BACKGROUND = Cmsj_pets.id("textures/gui/pets.png");
	private static final Identifier ROW_HOVER = Cmsj_pets.id("pet/row_hover");
	private static final Identifier ROW_SELECTED = Cmsj_pets.id("pet/row_selected");
	private static final Identifier STAR = Cmsj_pets.id("pet/star");
	private static final Identifier BAR_FRAME = Cmsj_pets.id("pet/bar_frame");
	private static final Identifier BAR_HEALTH = Cmsj_pets.id("pet/bar_health");
	private static final Identifier BAR_HUNGER = Cmsj_pets.id("pet/bar_hunger");
	private static final Identifier HEART = Identifier.withDefaultNamespace("hud/heart/full");
	private static final Identifier FOOD = Identifier.withDefaultNamespace("hud/food_full");

	private static final int INK = 0xFF4A2E1A;
	private static final int INK_SOFT = 0xFF8A6A4A;
	private static final int LIGHT = 0xFFF3E3C3;
	private static final int GOLD = 0xFFF2C94C;
	private static final int GREEN = 0xFF3E8E2E;
	private static final int AMBER = 0xFFC07A10;
	private static final int BLUE = 0xFF4A6FA5;
	private static final int RED = 0xFFB0302A;

	private static final int LIST_X = 12;
	private static final int LIST_Y = 26;
	private static final int ROW_W = 110;
	private static final int ROW_H = 25;
	private static final int VISIBLE_ROWS = 8;

	private static final int DETAIL_X = 189;
	private static final int DETAIL_W = 116;
	private static final int BAR_X = 150;
	private static final int BAR_W = 155;
	private static final int Y_HEALTH = 102;
	private static final int Y_HUNGER = 114;
	private static final int Y_XP = 126;
	private static final int BUTTON_W = 80;
	private static final int COL_1 = 139;
	private static final int COL_2 = 225;

	private static final int REFRESH_TICKS = 20;
	private static final int CONFIRM_TICKS = 60;

	private int leftPos;
	private int topPos;
	private int scroll;
	private @Nullable UUID selectedId;
	private int ticks;
	private int confirmRelease;
	private final Map<UUID, LivingEntity> previews = new HashMap<>();

	private @Nullable PetTextButton primaryButton;
	private @Nullable PetTextButton recallButton;
	private @Nullable PetTextButton locateButton;
	private @Nullable PetTextButton orderButton;
	private @Nullable PetTextButton favoriteButton;
	private @Nullable PetTextButton releaseButton;
	private @Nullable PetTextButton recallAllButton;
	private @Nullable PetTextButton storeAllButton;
	/** The tab shown: combat or sustenance pets. Kept between openings. */
	private static PetCategory category = PetCategory.COMBAT;

	public PetsScreen() {
		super(Component.translatable("screen.cmsj_pets.pets"));
	}

	private static Component tr(String key, Object... args) {
		return Component.translatable("screen.cmsj_pets.pets." + key, args);
	}

	@Override
	protected void init() {
		leftPos = (width - WIDTH) / 2;
		topPos = (height - HEIGHT) / 2;

		primaryButton = button(COL_1, 132,
				() -> isStored() ? tr("summon") : tr("store"),
				() -> isStored() && full()
						? tr("summon.limit." + category.getSerializedName(), ClientRoster.maxActive(category))
						: isStored() && swaps() ? tr("summon.swap") : isStored() ? tr("summon.tooltip") : tr("store.tooltip"),
				() -> send(isStored() ? Action.SUMMON : Action.STORE));
		recallButton = button(COL_2, 132, () -> tr("recall"), () -> tr("recall.tooltip"), () -> send(Action.RECALL));
		locateButton = button(COL_1, 155, () -> tr("locate"), () -> tr("locate.tooltip"), () -> send(Action.LOCATE));
		orderButton = button(COL_2, 155,
				() -> selected() != null && selected().staying() ? tr("follow") : tr("stay"),
				() -> selected() != null && !selected().loaded() ? tr("order.unloaded") : tr("order.tooltip"),
				() -> send(Action.TOGGLE_ORDER));
		favoriteButton = button(COL_1, 178,
				() -> selected() != null && selected().favorite() ? tr("unfavorite") : tr("favorite"),
				() -> tr("favorite.tooltip"), () -> send(Action.FAVORITE));
		releaseButton = button(COL_2, 178,
				() -> confirmRelease > 0 ? tr("release.confirm") : tr("release"),
				() -> tr("release.tooltip"), this::pressRelease);
		recallAllButton = button(COL_1, 205, () -> tr("recall_all"), () -> tr("recall_all.tooltip"), () -> sendAll(Action.RECALL_ALL));
		storeAllButton = button(COL_2, 205, () -> tr("store_all"), () -> tr("store_all.tooltip"), () -> sendAll(Action.STORE_ALL));
		tab(PetCategory.COMBAT, 8, new ItemStack(Items.IRON_SWORD));
		tab(PetCategory.SUSTENANCE, 38, new ItemStack(Items.WHEAT));
		tab(PetCategory.MOUNT, 68, new ItemStack(Items.SADDLE));
		addRenderableWidget(new PetTabButton(leftPos - 25, topPos + 98, new ItemStack(Items.BOOK),
				Component.translatable("screen.cmsj_pets.bestiary.tab"), false,
				() -> ClientPlayNetworking.send(PetActionPayload.of(Action.BESTIARY))));

		onRosterChanged();
	}

	private void tab(PetCategory tab, int y, ItemStack icon) {
		addRenderableWidget(new PetTabButton(leftPos - 25, topPos + y, icon, tr("tab." + tab.getSerializedName()), category == tab,
				() -> showTab(tab)));
	}

	/** Shows the pets of another category. */
	public void showTab(PetCategory tab) {
		if (category != tab) {
			category = tab;
			selectedId = null;
			scroll = 0;
			rebuildWidgets();
		}
	}

	/** No room for one more pet of the tab in the world. Mounts never fill up: summoning one swaps it with the mount out. */
	private boolean full() {
		return ClientRoster.maxActive(category) > 1 && activeCount() >= ClientRoster.maxActive(category);
	}

	/** Summoning stores the mount already out. */
	private boolean swaps() {
		return ClientRoster.maxActive(category) == 1 && activeCount() >= 1;
	}

	/** The tab the next pets screen opens on. */
	public static void openOn(PetCategory tab) {
		category = tab;
	}

	public static PetCategory shownTab() {
		return category;
	}

	private PetTextButton button(int x, int y, Supplier<Component> label,
								 Supplier<@Nullable Component> tooltip, Runnable onPress) {
		return addRenderableWidget(new PetTextButton(leftPos + x, topPos + y, BUTTON_W, label, tooltip, onPress));
	}

	// ---------------------------------------------------------------- state

	/** The pets of the open tab. */
	private List<RosterEntry> entries() {
		return ClientRoster.entries().stream().filter(entry -> PetCategory.of(entry.type()) == category).toList();
	}

	private @Nullable RosterEntry selected() {
		if (selectedId == null) {
			return null;
		}
		for (RosterEntry entry : entries()) {
			if (entry.id().equals(selectedId)) {
				return entry;
			}
		}
		return null;
	}

	private boolean isStored() {
		RosterEntry entry = selected();
		return entry != null && entry.stored();
	}

	private int activeCount() {
		return (int) entries().stream().filter(e -> !e.stored()).count();
	}

	/** Called when a new roster arrives from the server. */
	public void onRosterChanged() {
		List<RosterEntry> list = entries();
		if (selected() == null) {
			selectedId = list.isEmpty() ? null : list.getFirst().id();
			confirmRelease = 0;
		}
		scroll = Math.clamp(scroll, 0, Math.max(0, list.size() - VISIBLE_ROWS));
		previews.keySet().removeIf(id -> list.stream().noneMatch(e -> e.id().equals(id)));
		updateButtons();
	}

	private void updateButtons() {
		RosterEntry entry = selected();
		boolean has = entry != null;
		boolean anyActive = activeCount() > 0;
		boolean ready = has && !entry.downed() && !entry.recovering();
		setActive(primaryButton, ready && (!entry.stored() || !full()));
		setActive(recallButton, ready && (!entry.stored() || !full()));
		setActive(locateButton, has && !entry.stored());
		setActive(orderButton, has && entry.loaded() && !entry.downed());
		setActive(favoriteButton, has);
		setActive(releaseButton, has && !entry.downed());
		setActive(recallAllButton, anyActive);
		setActive(storeAllButton, anyActive);
		if (releaseButton != null) {
			releaseButton.setDanger(confirmRelease > 0);
		}
	}

	private static void setActive(@Nullable AbstractWidget widget, boolean active) {
		if (widget != null) {
			widget.active = active;
		}
	}

	private void send(Action action) {
		if (selectedId != null) {
			ClientPlayNetworking.send(new PetActionPayload(action, selectedId));
		}
	}

	private void sendAll(Action action) {
		ClientPlayNetworking.send(action == Action.REFRESH ? PetActionPayload.of(action) : PetActionPayload.of(action, category));
	}

	private void pressRelease() {
		if (confirmRelease > 0) {
			confirmRelease = 0;
			send(Action.RELEASE);
		} else {
			confirmRelease = CONFIRM_TICKS;
		}
		updateButtons();
	}

	private void select(UUID id) {
		if (!id.equals(selectedId)) {
			selectedId = id;
			confirmRelease = 0;
			updateButtons();
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (++ticks % REFRESH_TICKS == 0) {
			sendAll(Action.REFRESH);
		}
		if (confirmRelease > 0) {
			confirmRelease--;
		}
		updateButtons();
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
		return index < entries().size() ? index : -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		int index = rowAt(event.x(), event.y());
		if (index >= 0) {
			RosterEntry entry = entries().get(index);
			select(entry.id());
			AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
			if (doubleClick) {
				// Double click: bring the pet here (summons it when stored).
				send(Action.RECALL);
			}
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (rowAt(mouseX, mouseY) >= 0 || isOverList(mouseX, mouseY)) {
			scroll = Math.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, entries().size() - VISIBLE_ROWS));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	private boolean isOverList(double mouseX, double mouseY) {
		return mouseX >= leftPos + 8 && mouseX < leftPos + 130 && mouseY >= topPos + 22 && mouseY < topPos + 229;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (Cmsj_petsClient.OPEN_PETS.matches(event)) {
			onClose();
			return true;
		}
		if (event.key() == InputConstants.KEY_UP || event.key() == InputConstants.KEY_DOWN) {
			moveSelection(event.key() == InputConstants.KEY_UP ? -1 : 1);
			return true;
		}
		return super.keyPressed(event);
	}

	private void moveSelection(int delta) {
		List<RosterEntry> list = entries();
		if (list.isEmpty()) {
			return;
		}
		int index = 0;
		for (int i = 0; i < list.size(); i++) {
			if (list.get(i).id().equals(selectedId)) {
				index = i;
			}
		}
		index = Math.clamp(index + delta, 0, list.size() - 1);
		select(list.get(index).id());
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

		RosterEntry entry = selected();
		LivingEntity preview = entry == null ? null : preview(entry);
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

		graphics.text(font, tr("tab." + category.getSerializedName()), leftPos + 12, topPos + 9, LIGHT, false);
		int active = activeCount();
		Component counter = tr("counter", active, ClientRoster.maxActive(category), entries().size(), ClientRoster.maxTotal(category));
		graphics.text(font, counter, leftPos + WIDTH - 12 - font.width(counter), topPos + 9,
				active >= ClientRoster.maxActive(category) ? GOLD : LIGHT, false);

		extractList(graphics, mouseX, mouseY);
		extractDetails(graphics, mouseX, mouseY);
		super.extractRenderState(graphics);
	}

	private void extractList(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		List<RosterEntry> list = entries();
		int x0 = leftPos + LIST_X;
		int y0 = topPos + LIST_Y;
		if (list.isEmpty()) {
			int y = y0 + 60;
			for (FormattedCharSequence line : font.split(tr("empty"), ROW_W - 8)) {
				graphics.centeredText(font, line, x0 + ROW_W / 2, y, INK_SOFT);
				y += 10;
			}
			return;
		}

		int hovered = rowAt(mouseX, mouseY);
		for (int row = 0; row < VISIBLE_ROWS && scroll + row < list.size(); row++) {
			int index = scroll + row;
			RosterEntry entry = list.get(index);
			int y = y0 + row * ROW_H;
			boolean isSelected = entry.id().equals(selectedId);
			if (isSelected) {
				graphics.blitSprite(GuiPipeline.TEXTURED, ROW_SELECTED, x0, y, ROW_W, ROW_H - 1);
			} else if (index == hovered) {
				graphics.blitSprite(GuiPipeline.TEXTURED, ROW_HOVER, x0, y, ROW_W, ROW_H - 1);
			}

			graphics.item(iconOf(entry), x0 + 3, y + 4);
			int textX = x0 + 22;
			int right = x0 + ROW_W - 3;
			if (entry.favorite()) {
				graphics.blitSprite(GuiPipeline.TEXTURED, STAR, right - 9, y + 3, 9, 9);
				right -= 11;
			}
			String level = tr("level_short", entry.level()).getString();
			graphics.text(font, level, right - font.width(level), y + 3, XpBar.LEVEL_COLOR, false);
			right -= font.width(level) + 3;
			graphics.text(font, clip(entry.name().getString(), right - textX), textX, y + 3, INK, false);

			int color = statusColor(entry);
			graphics.fill(textX, y + 15, textX + 4, y + 19, color);
			graphics.text(font, statusShort(entry), textX + 6, y + 13, INK_SOFT, false);

			// Mini health bar on the right of the status line.
			int barX = x0 + ROW_W - 33;
			int barW = 29;
			graphics.fill(barX - 1, y + 15, barX + barW + 1, y + 19, 0xFF2A1A0E);
			float fraction = entry.maxHealth() > 0 ? Math.clamp(entry.health() / entry.maxHealth(), 0.0F, 1.0F) : 0.0F;
			graphics.fill(barX, y + 16, barX + Math.round(barW * fraction), y + 18, 0xFFD63030);
		}

		if (list.size() > VISIBLE_ROWS) {
			int trackX = x0 + ROW_W + 1;
			int trackH = VISIBLE_ROWS * ROW_H - 1;
			graphics.fill(trackX, y0, trackX + 3, y0 + trackH, 0xFFB09870);
			int thumbH = Math.max(12, trackH * VISIBLE_ROWS / list.size());
			int maxScroll = list.size() - VISIBLE_ROWS;
			int thumbY = y0 + (trackH - thumbH) * scroll / maxScroll;
			graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, 0xFF6B4226);
		}
	}

	private void extractDetails(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		RosterEntry entry = selected();
		int x = leftPos + DETAIL_X;
		int y = topPos + 30;
		if (entry == null) {
			for (FormattedCharSequence line : font.split(tr("hint"), DETAIL_W)) {
				graphics.text(font, line, x, y, INK_SOFT, false);
				y += 10;
			}
			return;
		}

		graphics.text(font, clip(entry.name().getString(), DETAIL_W), x, y, INK, false);
		Component level = Component.translatable("container.cmsj_pets.pet.level", entry.level());
		graphics.text(font, level, x + DETAIL_W - font.width(level), y + 11, XpBar.LEVEL_COLOR, false);
		graphics.text(font, clip(entry.type().getDescription().getString(), DETAIL_W - font.width(level) - 4), x, y + 11, INK_SOFT, false);

		int color = statusColor(entry);
		graphics.fill(x, y + 25, x + 5, y + 30, color);
		graphics.text(font, clip(statusLong(entry).getString(), DETAIL_W - 8), x + 8, y + 24, INK, false);

		int line = y + 37;
		for (Component text : placeLines(entry)) {
			graphics.text(font, clip(text.getString(), DETAIL_W), x, line, INK_SOFT, false);
			line += 10;
		}
		if (entry.downed()) {
			graphics.text(font, clip(tr("downed_hint").getString(), DETAIL_W), x, line, RED, false);
		}

		extractBar(graphics, HEART, BAR_HEALTH, Y_HEALTH, entry.maxHealth() > 0 ? entry.health() / entry.maxHealth() : 0.0F,
				Math.round(entry.health()) + " / " + Math.round(entry.maxHealth()));
		extractBar(graphics, FOOD, BAR_HUNGER, Y_HUNGER, entry.hunger() / PetData.MAX_HUNGER,
				Math.round(entry.hunger()) + " / " + Math.round(PetData.MAX_HUNGER));
		XpBar.extract(graphics, leftPos + 139, topPos + Y_XP, BAR_X + BAR_W + 2 - 139, entry.xp(), entry.xpNeeded());
		if (mouseX >= leftPos + 139 && mouseX < leftPos + BAR_X + BAR_W + 2 && mouseY >= topPos + Y_XP - 1 && mouseY < topPos + Y_XP + 5) {
			graphics.setTooltipForNextFrame(XpBar.tooltip(entry.level(), entry.xp(), entry.xpNeeded()), mouseX, mouseY);
		}
	}

	private void extractBar(GuiGraphicsExtractor graphics, Identifier icon, Identifier fill, int y, float fraction, String text) {
		int x = leftPos + BAR_X;
		int top = topPos + y;
		graphics.blitSprite(GuiPipeline.TEXTURED, icon, leftPos + 139, top + 1, 9, 9);
		graphics.blitSprite(GuiPipeline.TEXTURED, BAR_FRAME, x, top, BAR_W + 2, 11);
		int filled = Math.round(BAR_W * Math.clamp(fraction, 0.0F, 1.0F));
		if (filled > 0) {
			graphics.blitSprite(GuiPipeline.TEXTURED, fill, 156, 9, 0, 0, x + 1, top + 1, Math.min(filled, 156), 9);
		}
		graphics.text(font, text, x + 1 + (BAR_W - font.width(text)) / 2, top + 2, 0xFFFFFFFF, true);
	}

	private int statusColor(RosterEntry entry) {
		if (entry.downed() || entry.recovering()) {
			return RED;
		}
		return entry.stored() ? BLUE : entry.loaded() ? GREEN : AMBER;
	}

	private Component statusShort(RosterEntry entry) {
		if (entry.downed()) {
			return tr("status.downed_short", seconds(entry.downedTicks()));
		}
		if (entry.recovering()) {
			return tr("status.recovering_short", clock(entry.recoverTicks()));
		}
		return entry.stored() ? tr("status.stored") : entry.loaded() ? tr("status.active") : tr("status.far");
	}

	private Component statusLong(RosterEntry entry) {
		if (entry.downed()) {
			return tr("status.downed", seconds(entry.downedTicks()));
		}
		if (entry.recovering()) {
			return tr("status.recovering", clock(entry.recoverTicks()));
		}
		if (entry.stored()) {
			return entry.health() < entry.maxHealth() ? tr("status.resting") : tr("status.stored");
		}
		if (!entry.loaded()) {
			return tr("status.far");
		}
		return entry.staying() ? tr("status.staying") : tr("status.following");
	}

	private static int seconds(int ticks) {
		return (ticks + 19) / 20;
	}

	private static String clock(int ticks) {
		int seconds = seconds(ticks);
		return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
	}

	private List<Component> placeLines(RosterEntry entry) {
		if (entry.stored()) {
			return List.of(tr("place.stored"));
		}
		if (entry.pos().isEmpty()) {
			return List.of(tr("place.unknown"));
		}
		GlobalPos pos = entry.pos().get();
		BlockPos block = pos.pos();
		Component coords = tr("place.coords", block.getX(), block.getY(), block.getZ());
		if (minecraft.player != null && minecraft.player.level().dimension().equals(pos.dimension())) {
			int distance = (int) Math.sqrt(minecraft.player.blockPosition().distSqr(block));
			return List.of(coords, tr("place.distance", distance));
		}
		return List.of(coords, tr("place.dimension", pos.dimension().identifier().getPath()));
	}

	private String clip(String text, int room) {
		if (font.width(text) <= room) {
			return text;
		}
		return font.plainSubstrByWidth(text, room - font.width("...")) + "...";
	}

	private static ItemStack iconOf(RosterEntry entry) {
		return SpawnEggItem.byId(entry.type()).map(ItemStack::new).orElseGet(() -> new ItemStack(ModItems.COLLAR));
	}

	/** The pet itself when it is nearby, otherwise a stand-in of the same kind. */
	private @Nullable LivingEntity preview(RosterEntry entry) {
		if (minecraft.level == null) {
			return null;
		}
		if (entry.loaded()) {
			for (Entity entity : minecraft.level.entitiesForRendering()) {
				if (entity.getUUID().equals(entry.id()) && entity instanceof LivingEntity living) {
					return living;
				}
			}
		}
		return previews.computeIfAbsent(entry.id(), id -> {
			if (entry.type().create(minecraft.level, EntitySpawnReason.LOAD) instanceof LivingEntity living) {
				// Never added to the level, but rendering needs an id; negative ids are never used by real entities.
				living.setId(-1000 - previews.size());
				return living;
			}
			return null;
		});
	}
}
