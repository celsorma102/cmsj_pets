package com.cmsj.menu;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.Pets;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

public final class PetMenus {
	public static final ExtendedMenuType<PetMenu, Integer> PET = Registry.register(
			BuiltInRegistries.MENU, Cmsj_pets.id("pet"), new ExtendedMenuType<>(PetMenu::new, ByteBufCodecs.VAR_INT));

	public static final int MAX_NAME_LENGTH = 32;

	private PetMenus() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(RenamePetPayload.TYPE, RenamePetPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(RenamePetPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (player.containerMenu instanceof PetMenu menu && menu.getPet() != null && menu.stillValid(player)) {
				rename(menu.getPet(), payload.name());
			}
		});
	}

	public static void open(ServerPlayer player, Mob pet) {
		player.openMenu(new ExtendedMenuProvider<Integer>() {
			@Override
			public Integer getScreenOpeningData(ServerPlayer serverPlayer) {
				return pet.getId();
			}

			@Override
			public Component getDisplayName() {
				// The screen title is the kind of mob; its name has its own text box.
				return pet.getType().getDescription();
			}

			@Override
			public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player menuPlayer) {
				return new PetMenu(containerId, inventory, pet);
			}
		});
	}

	private static void rename(Mob pet, String rawName) {
		String name = rawName.strip();
		if (name.length() > MAX_NAME_LENGTH) {
			name = name.substring(0, MAX_NAME_LENGTH);
		}
		Pets.rename(pet, name);
	}
}
