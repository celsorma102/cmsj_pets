package com.cmsj.pet.level;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.PetConfig;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;

import java.util.HashMap;
import java.util.Map;

/** Loads the pet profiles from data packs and finds the one of each kind of mob. */
public final class PetProfiles extends SimpleJsonResourceReloadListener<PetProfile> {
	private static final String DEFAULT = "default";
	private static Map<Identifier, PetProfile> byType = Map.of();
	private static PetProfile fallback = PetProfile.FALLBACK;

	private PetProfiles() {
		super(PetProfile.CODEC, FileToIdConverter.json("pet_profiles"));
	}

	public static void init() {
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(Cmsj_pets.id("pet_profiles"), new PetProfiles());
	}

	public static PetProfile get(EntityType<?> type) {
		PetProfile profile = byType.getOrDefault(BuiltInRegistries.ENTITY_TYPE.getKey(type), fallback);
		int cap = PetConfig.get().maxLevel();
		return profile.maxLevel() <= cap ? profile : profile.withMaxLevel(cap);
	}

	@Override
	protected void apply(Map<Identifier, PetProfile> loaded, ResourceManager manager, ProfilerFiller profiler) {
		Map<Identifier, PetProfile> types = new HashMap<>();
		PetProfile newFallback = PetProfile.FALLBACK;
		for (Map.Entry<Identifier, PetProfile> entry : loaded.entrySet()) {
			String path = entry.getKey().getPath();
			int slash = path.indexOf('/');
			if (path.equals(DEFAULT)) {
				newFallback = entry.getValue();
			} else if (slash > 0) {
				// pet_profiles/minecraft/skeleton.json -> minecraft:skeleton
				types.put(Identifier.fromNamespaceAndPath(path.substring(0, slash), path.substring(slash + 1)), entry.getValue());
			} else {
				Cmsj_pets.LOGGER.warn("Pet profile {} should be at pet_profiles/<namespace>/<mob>.json", entry.getKey());
			}
		}
		byType = Map.copyOf(types);
		fallback = newFallback;
		Cmsj_pets.LOGGER.info("Loaded {} pet profiles", types.size());
	}
}
