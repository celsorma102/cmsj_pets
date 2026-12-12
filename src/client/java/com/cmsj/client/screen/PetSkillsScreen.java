package com.cmsj.client.screen;

import com.cmsj.Cmsj_pets;
import com.cmsj.item.ModItems;
import com.cmsj.pet.PetData;
import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetSkillPayload;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillBranch;
import com.cmsj.pet.skill.SkillNode;
import com.cmsj.pet.skill.SkillTree;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The pet's skill tree: three branches (damage, utility, resistance) of four tiers each. One point per level;
 * a tier opens after enough points in its branch. Textures: {@code tools/gen_gui_textures.py}.
 */
public class PetSkillsScreen extends Screen {
	private static final int WIDTH = 320;
	private static final int HEIGHT = 236;
	private static final Identifier BACKGROUND = Cmsj_pets.id("textures/gui/skills.png");
	private static final Identifier SKILL = Cmsj_pets.id("pet/skill");
	private static final Identifier SKILL_HOVER = Cmsj_pets.id("pet/skill_hover");
	private static final Identifier SKILL_LEARNED = Cmsj_pets.id("pet/skill_learned");
	private static final Identifier SKILL_MAXED = Cmsj_pets.id("pet/skill_maxed");
	private static final Identifier SKILL_LOCKED = Cmsj_pets.id("pet/skill_locked");

	private static final int[] CARD_X = {8, 111, 214};
	private static final int CARD_W = 98;
	/** Top of the nodes of each tier, and the dividers above tiers 1-3 (where the requirement is written). */
	private static final int[] TIER_Y = {45, 84, 124, 166};
	private static final int[] DIVIDER_Y = {76, 116, 156};
	private static final int NODE = 22;
	private static final int NODE_GAP = 6;

	private static final int INK = 0xFF4A2E1A;
	private static final int INK_SOFT = 0xFF8A6A4A;
	private static final int LIGHT = 0xFFF3E3C3;
	private static final int GOLD = 0xFFF2C94C;
	private static final int PARCHMENT = 0xFFE9DCC0;
	private static final int CONFIRM_TICKS = 60;

	private final Mob pet;
	private final SkillTree tree;
	private int leftPos;
	private int topPos;
	private int confirmReset;
	private @Nullable PetTextButton resetButton;

	public PetSkillsScreen(Mob pet) {
		super(Component.translatable("screen.cmsj_pets.skills"));
		this.pet = pet;
		this.tree = PetSkills.tree(pet);
	}

	@Override
	protected void init() {
		leftPos = (width - WIDTH) / 2;
		topPos = (height - HEIGHT) / 2;
		addRenderableWidget(new PetTabButton(leftPos - 25, topPos + 8, new ItemStack(ModItems.COLLAR),
				Component.translatable("container.cmsj_pets.pet.tab.status"), false,
				() -> send(PetSkillPayload.Action.OPEN_STATUS, "")));
		addRenderableWidget(new PetTabButton(leftPos - 25, topPos + 38, new ItemStack(Items.ENCHANTED_BOOK),
				Component.translatable("container.cmsj_pets.pet.skills"), true, () -> {
		}));
		addRenderableWidget(new PetTabButton(leftPos - 25, topPos + 68, new ItemStack(Items.SPYGLASS),
				Component.translatable("container.cmsj_pets.pet.stats"), false, () -> PetStatsScreen.open(minecraft, pet)));
		resetButton = addRenderableWidget(new PetTextButton(leftPos + WIDTH - 12 - 80, topPos + 210, 80,
				() -> Component.translatable(confirmReset > 0 ? "screen.cmsj_pets.skills.reset.confirm" : "screen.cmsj_pets.skills.reset"),
				() -> Component.translatable("screen.cmsj_pets.skills.reset.tooltip"),
				this::pressReset));
		updateReset();
	}

	private @Nullable PetData data() {
		return Pets.get(pet);
	}

	private void send(PetSkillPayload.Action action, String node) {
		ClientPlayNetworking.send(new PetSkillPayload(pet.getId(), action, node));
	}

	private void pressReset() {
		if (confirmReset > 0) {
			confirmReset = 0;
			send(PetSkillPayload.Action.RESET, "");
		} else {
			confirmReset = CONFIRM_TICKS;
		}
		updateReset();
	}

	private void updateReset() {
		PetData data = data();
		if (resetButton != null) {
			resetButton.active = data != null && !data.skills().isEmpty();
			resetButton.setDanger(confirmReset > 0);
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (confirmReset > 0) {
			confirmReset--;
		}
		updateReset();
		if (!pet.isAlive() || pet.isRemoved() || data() == null
				|| (minecraft.player != null && minecraft.player.distanceToSqr(pet) > 16.0 * 16.0)) {
			onClose();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ---------------------------------------------------------------- layout

	private int nodeX(SkillNode node) {
		List<SkillNode> row = tree.nodes(node.branch(), node.tier());
		int index = row.indexOf(node);
		int rowWidth = row.size() * NODE + (row.size() - 1) * NODE_GAP;
		return leftPos + CARD_X[node.branch().ordinal()] + (CARD_W - rowWidth) / 2 + index * (NODE + NODE_GAP);
	}

	private int nodeY(SkillNode node) {
		return topPos + TIER_Y[node.tier()];
	}

	private @Nullable SkillNode nodeAt(double mouseX, double mouseY) {
		for (SkillNode node : tree.nodes()) {
			int x = nodeX(node);
			int y = nodeY(node);
			if (mouseX >= x && mouseX < x + NODE && mouseY >= y && mouseY < y + NODE) {
				return node;
			}
		}
		return null;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		SkillNode node = nodeAt(event.x(), event.y());
		PetData data = data();
		if (node != null && data != null) {
			if (PetSkills.check(tree, data, node) == PetSkills.LearnResult.LEARNED) {
				send(PetSkillPayload.Action.LEARN, node.id());
				AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
			}
			return true;
		}
		return false;
	}

	// ---------------------------------------------------------------- drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		graphics.blit(GuiPipeline.TEXTURED, BACKGROUND, leftPos, topPos, 0.0F, 0.0F, WIDTH, HEIGHT, 512, 256);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		PetData data = data();
		if (data != null) {
			Component name = pet.getDisplayName();
			Component title = Component.translatable("screen.cmsj_pets.skills.title", name);
			graphics.text(font, title, leftPos + 12, topPos + 9, LIGHT, false);
			int available = PetSkills.available(data);
			Component points = Component.translatable("screen.cmsj_pets.skills.points", available, data.level());
			graphics.text(font, points, leftPos + WIDTH - 12 - font.width(points), topPos + 9, available > 0 ? GOLD : LIGHT, false);

			for (SkillBranch branch : SkillBranch.values()) {
				extractBranch(graphics, data, branch);
			}
			SkillNode hovered = nodeAt(mouseX, mouseY);
			for (SkillNode node : tree.nodes()) {
				extractNode(graphics, data, node, node == hovered);
			}
			Component hint = Component.translatable("screen.cmsj_pets.skills.hint");
			graphics.text(font, hint, leftPos + 12, topPos + 216, LIGHT, false);
			if (hovered != null) {
				graphics.setTooltipForNextFrame(tooltip(data, hovered), mouseX, mouseY);
			}
		}
		super.extractRenderState(graphics);
	}

	private void extractBranch(GuiGraphicsExtractor graphics, PetData data, SkillBranch branch) {
		int x0 = leftPos + CARD_X[branch.ordinal()];
		int spent = PetSkills.spentIn(tree, data.skills(), branch);
		Component header = Component.translatable("screen.cmsj_pets.skills.branch." + branch.key(tree.category()));
		String count = " " + spent;
		int width = font.width(header) + font.width(count);
		int x = x0 + (CARD_W - width) / 2;
		graphics.text(font, header, x, topPos + 27, branch.color(), false);
		graphics.text(font, count, x + font.width(header), topPos + 27, INK_SOFT, false);

		for (int tier = 1; tier < SkillBranch.tierCount(); tier++) {
			int need = SkillBranch.pointsForTier(tier);
			String label = Component.translatable("screen.cmsj_pets.skills.tier", need).getString();
			int labelWidth = font.width(label);
			int lx = x0 + (CARD_W - labelWidth) / 2;
			int ly = topPos + DIVIDER_Y[tier - 1] - 4;
			graphics.fill(lx - 3, ly, lx + labelWidth + 2, ly + 9, PARCHMENT);
			graphics.text(font, label, lx, ly + 1, spent >= need ? INK_SOFT : 0xFFA03020, false);
		}
	}

	private void extractNode(GuiGraphicsExtractor graphics, PetData data, SkillNode node, boolean hovered) {
		int x = nodeX(node);
		int y = nodeY(node);
		int rank = data.rank(node.id());
		PetSkills.LearnResult state = PetSkills.check(tree, data, node);
		Identifier face = rank >= node.maxRank() ? SKILL_MAXED
				: state == PetSkills.LearnResult.LOCKED ? SKILL_LOCKED
				: rank > 0 ? SKILL_LEARNED
				: hovered && state == PetSkills.LearnResult.LEARNED ? SKILL_HOVER : SKILL;
		graphics.blitSprite(GuiPipeline.TEXTURED, face, x, y, NODE, NODE);
		graphics.item(new ItemStack(node.icon()), x + 3, y + 3);
		if (state == PetSkills.LearnResult.LOCKED) {
			graphics.fill(x + 2, y + 2, x + NODE - 2, y + NODE - 2, 0x88302418);
		} else if (state == PetSkills.LearnResult.LEARNED && hovered && rank > 0) {
			graphics.fill(x + 2, y + 2, x + NODE - 2, y + NODE - 2, 0x30FFFFFF);
		}
		String badge = rank + "/" + node.maxRank();
		graphics.text(font, badge, x + NODE - font.width(badge) + 1, y + NODE - 7, rank > 0 ? GOLD : LIGHT, true);
	}

	private List<FormattedCharSequence> tooltip(PetData data, SkillNode node) {
		int rank = data.rank(node.id());
		List<FormattedCharSequence> lines = new ArrayList<>();
		lines.add(Component.translatable(node.key()).withStyle(ChatFormatting.GOLD).getVisualOrderText());
		lines.add(Component.translatable("screen.cmsj_pets.skills.rank", rank, node.maxRank())
				.withStyle(ChatFormatting.GRAY).getVisualOrderText());
		lines.addAll(font.split(description(node, Math.max(1, rank)), 190));
		if (rank > 0 && rank < node.maxRank() && node.mainStat().unit() != PetStat.Unit.FLAG) {
			lines.add(Component.translatable("screen.cmsj_pets.skills.next", node.mainStat().format(node.value(rank + 1)))
					.withStyle(ChatFormatting.DARK_AQUA).getVisualOrderText());
		}
		MutableComponent status = switch (PetSkills.check(tree, data, node)) {
			case MAXED -> Component.translatable("screen.cmsj_pets.skills.maxed").withStyle(ChatFormatting.GOLD);
			case LOCKED -> Component.translatable("screen.cmsj_pets.skills.locked", SkillBranch.pointsForTier(node.tier()),
					Component.translatable("screen.cmsj_pets.skills.branch." + node.branch().key(tree.category()))).withStyle(ChatFormatting.RED);
			case NO_POINTS -> Component.translatable("screen.cmsj_pets.skills.no_points").withStyle(ChatFormatting.RED);
			default -> Component.translatable("screen.cmsj_pets.skills.learn").withStyle(ChatFormatting.GREEN);
		};
		lines.add(status.getVisualOrderText());
		return lines;
	}

	private Component description(SkillNode node, int rank) {
		return Component.translatable(node.key() + ".desc", node.mainStat().format(node.value(rank))).withStyle(ChatFormatting.WHITE);
	}
}
