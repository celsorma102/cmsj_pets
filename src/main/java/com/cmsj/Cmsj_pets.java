package com.cmsj;

import com.cmsj.item.ModItems;
import com.cmsj.menu.PetMenus;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCommands;
import com.cmsj.pet.PetConfig;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.PetEvents;
import com.cmsj.pet.PetInteractions;
import com.cmsj.pet.bestiary.PetBestiary;
import com.cmsj.pet.kind.PetKindEvents;
import com.cmsj.pet.kind.PetKindRegistry;
import com.cmsj.pet.kind.PetMounts;
import com.cmsj.pet.kind.PetPassives;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.level.PetProfiles;
import com.cmsj.pet.roster.PetKeeper;
import com.cmsj.pet.skill.PetAbilities;
import com.cmsj.pet.skill.PetSkillNetworking;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Cmsj_pets implements ModInitializer {
	public static final String MOD_ID = "cmsj_pets";

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		PetConfig.init();
		PetAttachments.init();
		ModItems.init();
		PetMenus.init();
		PetEvents.init();
		PetInteractions.init();
		PetKeeper.init();
		PetBestiary.init();
		com.cmsj.compat.tacz.TaczCompat.init();
		PetCommands.init();
		PetProfiles.init();
		SkillTrees.init();
		PetLevels.init();
		PetAbilities.init();
		PetPassives.init();
		PetMounts.init();
		PetKindRegistry.init();
		PetKindEvents.init();
		PetDowned.init();
		PetSkillNetworking.init();
		LOGGER.info("cmsj_pets loaded");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
