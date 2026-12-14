package com.cmsj.client.screen;

import com.cmsj.Cmsj_pets;
import com.cmsj.item.ModItems;
import com.cmsj.menu.PetMenu;
import com.cmsj.menu.PetMenus;
import com.cmsj.menu.RenamePetPayload;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.PetStance;
import com.cmsj.pet.Pets;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Pet screen, leather and gold theme. Textures come from {@code tools/gen_gui_textures.py};
 * the positions below must match that script and {@link PetMenu}.
 */
public class PetScreen extends AbstractContainerScreen<PetMenu> {
	private static final int WIDTH = 300;
	private static final int HEIGHT = 222;

	private static final Identifier BACKGROUND = Cmsj_pets.id("textures/gui/pet.png");
	private static final Identifier SLOT = Cmsj_pets.id("pet/slot");
	private static final Identifier BAR_FRAME = Cmsj_pets.id("pet/bar_frame");
	private static final Identifier BAR_HEALTH = Cmsj_pets.id("pet/bar_health");
	private static final Identifier BAR_HUNGER = Cmsj_pets.id("pet/bar_hunger");
	private static final Identifier HEART = Identifier.withDefaultNamespace("hud/heart/full");
	private static final Identifier FOOD = Identifier.withDefaultNamespace("hud/food_full");

	private static final int INK = 0xFF4A2E1A;
	private static final int INK_SOFT = 0xFF8A6A4A;
	private static final int NAME_COLOR = 0xFFF3E3C3;

	private static final int PANEL_X = 118;
	private static final int BAR_X = 129;
	private static final int BAR_W = 156;
	private static final int Y_HEALTH = 40;
	private static final int Y_HUNGER = 54;
	private static final int Y_XP = 66;
	private static final int Y_ORDER = 70;
	private static final int Y_STANCE = 93;
	private static final int BUTTONS_RIGHT = 286;

	private @Nullable EditBox nameBox;
	private String sentName = "";

	public PetScreen(PetMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, WIDTH, HEIGHT);
		this.inventoryLabelX = 13;
		this.inventoryLabelY = 126;
	}

	@Override
	protected void init() {
		super.init();
		Mob pet = menu.getPet();

		sentName = pet != null && pet.getCustomName() != null ? pet.getCustomName().getString() : "";
		nameBox = new EditBox(font, leftPos + 121, topPos + 24, 164, 10, Component.translatable("container.cmsj_pets.pet.name"));
		nameBox.setMaxLength(PetMenus.MAX_NAME_LENGTH);
		nameBox.setBordered(false);
		nameBox.setTextColor(NAME_COLOR);
		nameBox.setValue(sentName);
		if (pet != null) {
			nameBox.setHint(pet.getType().getDescription());
		}
		addRenderableWidget(nameBox);

		addOrderButton(PetOrder.FOLLOW, 1, PetMenu.BUTTON_FOLLOW, "icon_follow");
		addOrderButton(PetOrder.STAY, 0, PetMenu.BUTTON_STAY, "icon_stay");
		PetStance[] stances = PetStance.values();
		for (int i = 0; i < stances.length; i++) {
			PetStance stance = stances[i];
			String key = "container.cmsj_pets.pet.stance." + stance.getSerializedName();
			int x = leftPos + BUTTONS_RIGHT - 20 - (stances.length - 1 - i) * 22;
			addRenderableWidget(new PetIconButton(x, topPos + Y_STANCE, Cmsj_pets.id("pet/icon_" + stance.getSerializedName()),
					Component.translatable(key), Component.translatable(key + ".tooltip"),
					() -> stanceIs(stance), () -> pressButton(PetMenu.BUTTON_STANCE_BASE + stance.ordinal())));
		}

		// Tabs: status (this screen) and the skill tree.
		addRenderableWidget(new PetTabButton(leftPos - 25, topPos + 8, new ItemStack(ModItems.COLLAR),
				Component.translatable("container.cmsj_pets.pet.tab.status"), true, () -> {
		}));
		addRenderableWidget(new PetTabButton(leftPos - 25, topPos + 38, new ItemStack(Items.ENCHANTED_BOOK),
				Component.translatable("container.cmsj_pets.pet.skills"), false, this::openSkills));
		addRenderableWidget(new PetTabButton(leftPos - 25, topPos + 68, new ItemStack(Items.SPYGLASS),
				Component.translatable("container.cmsj_pets.pet.stats"), false, this::openStats));
		if (pet != null && PetCategory.isMount(pet)) {
			addRenderableWidget(new PetTabButton(leftPos - 25, topPos + 98, new ItemStack(Items.BUNDLE),
					Component.translatable("container.cmsj_pets.pet.saddlebags"), false, () -> pressButton(PetMenu.BUTTON_BAGS)));
		}
	}

	/** The strip of tabs left of the panel, which other mods' panels must not cover. */
	public Rect2i tabArea() {
		return new Rect2i(leftPos - 25, topPos + 8, 25, 120);
	}

	private void openStats() {
		Mob pet = menu.getPet();
		if (pet != null && minecraft.player != null) {
			minecraft.player.closeContainer();
			PetStatsScreen.open(minecraft, pet);
		}
	}

	private void openSkills() {
		Mob pet = menu.getPet();
		if (pet != null && minecraft.player != null) {
			minecraft.player.closeContainer();
			minecraft.gui.setScreen(new PetSkillsScreen(pet));
		}
	}

	/** @param slotFromRight 0 is the rightmost button of the row */
	private void addOrderButton(PetOrder order, int slotFromRight, int buttonId, String icon) {
		String key = "container.cmsj_pets.pet.order." + order.getSerializedName();
		int x = leftPos + BUTTONS_RIGHT - 20 - slotFromRight * 22;
		addRenderableWidget(new PetIconButton(x, topPos + Y_ORDER, Cmsj_pets.id("pet/" + icon),
				Component.translatable(key), Component.translatable(key + ".tooltip"),
				() -> orderIs(order), () -> pressButton(buttonId)));
	}

	private boolean orderIs(PetOrder order) {
		PetData data = petData();
		return data != null && data.order() == order;
	}

	private boolean stanceIs(PetStance stance) {
		PetData data = petData();
		return data != null && data.stance() == stance;
	}

	private void pressButton(int buttonId) {
		if (minecraft != null && minecraft.gameMode != null) {
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, buttonId);
		}
	}

	private @Nullable PetData petData() {
		Mob pet = menu.getPet();
		return pet == null ? null : Pets.get(pet);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (nameBox != null && nameBox.isFocused()) {
			if (event.isEscape()) {
				onClose();
				return true;
			}
			if (event.isConfirmation()) {
				sendName();
				nameBox.setFocused(false);
				setFocused(null);
				return true;
			}
			nameBox.keyPressed(event);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void removed() {
		sendName();
		super.removed();
	}

	private void sendName() {
		if (nameBox != null && !nameBox.getValue().equals(sentName)) {
			sentName = nameBox.getValue();
			ClientPlayNetworking.send(new RenamePetPayload(sentName));
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		super.extractRenderState(graphics);
		extractHungerTooltip(graphics, mouseX, mouseY);
		PetData data = petData();
		if (data != null && mouseX >= leftPos + PANEL_X && mouseX < leftPos + BAR_X + BAR_W + 2
				&& mouseY >= topPos + Y_XP - 1 && mouseY < topPos + Y_XP + 4) {
			graphics.setTooltipForNextFrame(XpBar.tooltip(data.level(), data.xp(), data.xpNeeded()), mouseX, mouseY);
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		graphics.blit(GuiPipeline.TEXTURED, BACKGROUND, leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, 512, 256);

		// Equipment slots only exist for pets that use them; the inventory slots are part of the background.
		for (int i = 0; i < PetMenu.PET_SLOT_COUNT; i++) {
			Slot slot = menu.slots.get(i);
			if (slot.isActive()) {
				graphics.blitSprite(GuiPipeline.TEXTURED, SLOT, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18);
			}
		}

		Mob pet = menu.getPet();
		if (pet != null) {
			int size = (int) Math.min(30.0F, 50.0F / Math.max(pet.getBbHeight(), pet.getBbWidth()));
			EntityPortraitWidget.extractEntityInInventoryFollowsMouse(graphics, leftPos + 32, topPos + 23, leftPos + 85, topPos + 96,
					size, 0.0625F, pet);
			extractBar(graphics, HEART, BAR_HEALTH, Y_HEALTH, pet.getHealth() / pet.getMaxHealth());
		}
		PetData data = petData();
		if (data != null) {
			extractBar(graphics, FOOD, BAR_HUNGER, Y_HUNGER, data.hunger() / PetData.MAX_HUNGER);
			XpBar.extract(graphics, leftPos + PANEL_X, topPos + Y_XP, BAR_X + BAR_W + 2 - PANEL_X, data.xp(), data.xpNeeded());
		}
	}

	private void extractBar(GuiGraphicsExtractor graphics, Identifier icon, Identifier fill, int y, float fraction) {
		int x = leftPos + BAR_X;
		int top = topPos + y;
		graphics.blitSprite(GuiPipeline.TEXTURED, icon, leftPos + PANEL_X, top + 1, 9, 9);
		graphics.blitSprite(GuiPipeline.TEXTURED, BAR_FRAME, x, top, BAR_W + 2, 11);
		int filled = Math.round(BAR_W * Math.clamp(fraction, 0.0F, 1.0F));
		if (filled > 0) {
			graphics.blitSprite(GuiPipeline.TEXTURED, fill, BAR_W, 9, 0, 0, x + 1, top + 1, filled, 9);
		}
	}

	private void extractHungerTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (petData() == null) {
			return;
		}
		int x0 = leftPos + PANEL_X;
		int y0 = topPos + Y_HUNGER;
		if (mouseX >= x0 && mouseX < leftPos + BAR_X + BAR_W + 2 && mouseY >= y0 && mouseY < y0 + 11) {
			List<FormattedCharSequence> lines = new ArrayList<>(font.split(Component.translatable("container.cmsj_pets.pet.hunger.tooltip"), 170));
			graphics.setTooltipForNextFrame(lines, mouseX, mouseY);
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics) {
		PetData levelData = petData();
		int titleRoom = 92;
		if (levelData != null) {
			Component level = Component.translatable("container.cmsj_pets.pet.level", levelData.level());
			graphics.text(font, level, 106 - font.width(level), 12, XpBar.LEVEL_COLOR, false);
			titleRoom -= font.width(level) + 4;
		}
		String shownTitle = title.getString();
		if (font.width(shownTitle) > titleRoom) {
			shownTitle = font.plainSubstrByWidth(shownTitle, titleRoom - font.width("...")) + "...";
		}
		graphics.text(font, shownTitle, 13, 12, INK, false);
		graphics.text(font, Component.translatable("container.cmsj_pets.pet.name"), PANEL_X, 11, INK, false);
		graphics.text(font, Component.translatable("container.cmsj_pets.pet.order"), PANEL_X, Y_ORDER + 6, INK, false);
		graphics.text(font, Component.translatable("container.cmsj_pets.pet.stance"), PANEL_X, Y_STANCE + 6, INK, false);
		graphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, INK, false);

		Mob pet = menu.getPet();
		PetData data = petData();
		if (pet != null) {
			barText(graphics, Math.round(pet.getHealth()) + " / " + Math.round(pet.getMaxHealth()), Y_HEALTH);
		}
		if (data != null) {
			barText(graphics, Math.round(data.hunger()) + " / " + Math.round(PetData.MAX_HUNGER), Y_HUNGER);
		}

		if (!menu.hasEquipment()) {
			int y = 99;
			for (FormattedCharSequence line : font.split(Component.translatable("container.cmsj_pets.pet.no_equipment"), 92)) {
				graphics.text(font, line, 58 - font.width(line) / 2, y, INK_SOFT, false);
				y += 9;
			}
		}
	}

	private void barText(GuiGraphicsExtractor graphics, String text, int y) {
		graphics.text(font, text, BAR_X + 1 + (BAR_W - font.width(text)) / 2, y + 2, 0xFFFFFFFF, true);
	}
}
