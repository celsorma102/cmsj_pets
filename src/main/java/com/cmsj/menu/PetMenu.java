package com.cmsj.menu;

import com.cmsj.pet.PetOrder;
import com.cmsj.pet.PetStance;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetMounts;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ArmorSlot;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The pet screen's server logic: the pet's equipment slots (when its kind uses equipment),
 * the player's inventory, and the order/stance buttons.
 */
public class PetMenu extends AbstractContainerMenu {
	public static final int BUTTON_FOLLOW = 0;
	public static final int BUTTON_STAY = 1;
	public static final int BUTTON_BAGS = 2;
	public static final int BUTTON_STANCE_BASE = 10;

	/** Slot positions, shared with the screen so both draw the same layout. */
	public static final int ARMOR_X = 13;
	public static final int EQUIPMENT_Y = 24;
	public static final int HANDS_X = 89;
	public static final int PLAYER_INV_X = 70;
	public static final int PLAYER_INV_Y = 137;
	public static final int PET_SLOT_COUNT = 6;

	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	private final @Nullable Mob pet;
	private final boolean hasEquipment;

	/** Client constructor: finds the pet by the entity id the server sent. */
	public PetMenu(int containerId, Inventory playerInventory, Integer petId) {
		this(containerId, playerInventory, playerInventory.player.level().getEntity(petId) instanceof Mob mob ? mob : null);
	}

	public PetMenu(int containerId, Inventory playerInventory, @Nullable Mob pet) {
		super(PetMenus.PET, containerId);
		this.pet = pet;
		this.hasEquipment = pet != null && Pets.hasEquipment(pet);

		for (int i = 0; i < ARMOR.length; i++) {
			EquipmentSlot slot = ARMOR[i];
			int y = EQUIPMENT_Y + i * 18;
			if (pet != null) {
				addSlot(new ArmorSlot(pet.createEquipmentSlotContainer(slot), pet, slot, 0, ARMOR_X, y, emptyIcon(slot)) {
					@Override
					public boolean isActive() {
						return hasEquipment;
					}
				});
			} else {
				addSlot(inactiveSlot(ARMOR_X, y));
			}
		}
		addSlot(handSlot(EquipmentSlot.MAINHAND, HANDS_X, EQUIPMENT_Y + 36));
		addSlot(handSlot(EquipmentSlot.OFFHAND, HANDS_X, EQUIPMENT_Y + 54));

		addStandardInventorySlots(playerInventory, PLAYER_INV_X, PLAYER_INV_Y);
	}

	public @Nullable Mob getPet() {
		return pet;
	}

	public boolean hasEquipment() {
		return hasEquipment;
	}

	private Slot handSlot(EquipmentSlot slot, int x, int y) {
		if (pet == null) {
			return inactiveSlot(x, y);
		}
		Container container = pet.createEquipmentSlotContainer(slot);
		return new Slot(container, 0, x, y, Slot.Section.EQUIPMENT) {
			@Override
			public boolean isActive() {
				return hasEquipment;
			}

			@Override
			public @Nullable Identifier getNoItemIcon() {
				return slot == EquipmentSlot.OFFHAND ? InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD : null;
			}
		};
	}

	private static Slot inactiveSlot(int x, int y) {
		return new Slot(new SimpleContainer(1), 0, x, y, Slot.Section.EQUIPMENT) {
			@Override
			public boolean isActive() {
				return false;
			}
		};
	}

	private static Identifier emptyIcon(EquipmentSlot slot) {
		return switch (slot) {
			case HEAD -> InventoryMenu.EMPTY_ARMOR_SLOT_HELMET;
			case CHEST -> InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE;
			case LEGS -> InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS;
			default -> InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS;
		};
	}

	@Override
	public boolean clickMenuButton(Player player, int buttonId) {
		if (pet == null || !Pets.isOwnedBy(pet, player)) {
			return false;
		}
		if (buttonId == BUTTON_FOLLOW || buttonId == BUTTON_STAY) {
			Pets.setOrder(pet, buttonId == BUTTON_FOLLOW ? PetOrder.FOLLOW : PetOrder.STAY);
			return true;
		}
		if (buttonId == BUTTON_BAGS && player instanceof ServerPlayer serverPlayer) {
			return PetMounts.openBags(serverPlayer, pet);
		}
		int stance = buttonId - BUTTON_STANCE_BASE;
		if (stance >= 0 && stance < PetStance.values().length) {
			Pets.setStance(pet, PetStance.values()[stance]);
			return true;
		}
		return false;
	}

	@Override
	public boolean stillValid(Player player) {
		return pet != null && pet.isAlive() && Pets.isOwnedBy(pet, player) && player.isWithinEntityInteractionRange(pet, 4.0);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		Slot slot = slots.get(slotIndex);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();
		int playerStart = PET_SLOT_COUNT;
		int playerEnd = slots.size();

		if (slotIndex < playerStart) {
			if (!moveItemStackTo(stack, playerStart, playerEnd, true)) {
				return ItemStack.EMPTY;
			}
		} else if (!hasEquipment || !moveToPetSlot(stack)) {
			int hotbarStart = playerEnd - 9;
			boolean inHotbar = slotIndex >= hotbarStart;
			if (!moveItemStackTo(stack, inHotbar ? playerStart : hotbarStart, inHotbar ? hotbarStart : playerEnd, false)) {
				return ItemStack.EMPTY;
			}
		}

		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return original;
	}

	/** Shift-click from the player inventory: armor goes to its armor slot, anything else to the main hand. */
	private boolean moveToPetSlot(ItemStack stack) {
		for (int i = 0; i < ARMOR.length; i++) {
			Slot target = slots.get(i);
			if (!target.hasItem() && target.mayPlace(stack)) {
				return moveItemStackTo(stack, i, i + 1, false);
			}
		}
		int mainHand = ARMOR.length;
		if (pet != null && !slots.get(mainHand).hasItem() && pet.getEquipmentSlotForItem(stack) == EquipmentSlot.MAINHAND) {
			return moveItemStackTo(stack, mainHand, mainHand + 1, false);
		}
		return false;
	}
}
