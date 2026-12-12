package com.cmsj.client;

import com.cmsj.Cmsj_pets;
import com.cmsj.client.screen.BestiaryScreen;
import com.cmsj.client.screen.PetScreen;
import com.cmsj.client.screen.PetStatsScreen;
import com.cmsj.client.screen.PetsScreen;
import com.cmsj.menu.PetMenu;
import com.cmsj.menu.PetMenus;
import com.cmsj.pet.bestiary.BestiaryPayload;
import com.cmsj.pet.roster.PetActionPayload;
import com.cmsj.pet.roster.RosterPayload;
import com.cmsj.pet.skill.PetStatsPayload;
import com.cmsj.pet.skill.SkillTrees;
import com.cmsj.pet.skill.SkillTreesPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public class Cmsj_petsClient implements ClientModInitializer {
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Cmsj_pets.id("pets"));
	public static final KeyMapping OPEN_PETS = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.cmsj_pets.open_pets", InputConstants.KEY_P, CATEGORY));

	@Override
	public void onInitializeClient() {
		// Fabric keeps the client registries open while mods initialize.
		Registry.register(BuiltInClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(PetMenus.PET),
				(MenuScreens.ScreenConstructor<PetMenu, PetScreen>) PetScreen::new);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (OPEN_PETS.consumeClick()) {
				if (client.player != null && client.gui.screen() == null) {
					ClientPlayNetworking.send(PetActionPayload.of(PetActionPayload.Action.OPEN));
				}
			}
		});

		// In single player the client already shares the server's trees.
		ClientPlayNetworking.registerGlobalReceiver(SkillTreesPayload.TYPE, (payload, context) -> {
			if (!context.client().hasSingleplayerServer()) {
				SkillTrees.set(payload.trees());
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(BestiaryPayload.TYPE, (payload, context) -> {
			ClientBestiary.set(payload.entries(), payload.weakenedPercent());
			Minecraft minecraft = context.client();
			if (minecraft.gui.screen() instanceof BestiaryScreen screen) {
				screen.onBestiaryChanged();
			} else {
				minecraft.gui.setScreen(new BestiaryScreen());
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(PetStatsPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof PetStatsScreen screen && screen.petId() == payload.entityId()) {
				screen.setEntries(payload.entries());
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(RosterPayload.TYPE, (payload, context) -> {
			ClientRoster.set(payload.entries(), payload.limits());
			Minecraft minecraft = context.client();
			if (minecraft.gui.screen() instanceof PetsScreen screen) {
				screen.onRosterChanged();
			} else if (payload.open()) {
				minecraft.gui.setScreen(new PetsScreen());
			}
		});
	}
}
