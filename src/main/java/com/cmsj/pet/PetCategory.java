package com.cmsj.pet;

import com.cmsj.Cmsj_pets;
import com.mojang.serialization.Codec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;

/**
 * Combat pets fight with their vanilla attacks; sustenance pets never attack: they produce and support;
 * mounts carry their owner and the owner's things. Each category has its own limits of pets in the world and owned in all.
 */
public enum PetCategory implements StringRepresentable {
	COMBAT("combat", 6, 20),
	SUSTENANCE("sustenance", 10, 30),
	/** Only one mount out at a time: summoning another stores the one in the world. */
	MOUNT("mount", 1, 10);

	public static final Codec<PetCategory> CODEC = StringRepresentable.fromEnum(PetCategory::values);
	/** Sustenance (passive) mobs: {@code data/cmsj_pets/tags/entity_type/passive.json}. */
	public static final TagKey<EntityType<?>> PASSIVE = TagKey.create(Registries.ENTITY_TYPE, Cmsj_pets.id("passive"));
	/** Mounts and pack animals: {@code data/cmsj_pets/tags/entity_type/mount.json}. */
	public static final TagKey<EntityType<?>> MOUNTS = TagKey.create(Registries.ENTITY_TYPE, Cmsj_pets.id("mount"));
	/** Most pets one player can own, all categories together, whatever the config says. */
	public static final int MAX_OWNED = 3 * PetConfig.MAX_OWNED_PER_CATEGORY;

	private final String name;

	/** The numbers are the defaults; the limits in use come from {@link PetConfig}. */
	PetCategory(String name, int defaultActive, int defaultTotal) {
		this.name = name;
	}

	public static PetCategory of(EntityType<?> type) {
		var holder = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type);
		return holder.is(PASSIVE) ? SUSTENANCE : holder.is(MOUNTS) ? MOUNT : COMBAT;
	}

	public static PetCategory of(Entity entity) {
		return of(entity.getType());
	}

	/** Sustenance mobs with no baby form to bond with (a frog's young is a tadpole, bats have none): any adult accepts the Collar. */
	public static boolean hasNoYoung(EntityType<?> type) {
		return type == EntityTypes.FROG || type == EntityTypes.BAT;
	}

	public static boolean isPassive(Entity entity) {
		return of(entity) == SUSTENANCE;
	}

	public static boolean isMount(Entity entity) {
		return of(entity) == MOUNT;
	}

	/** Combat pets are the only ones that pick fights. */
	public static boolean fights(Entity entity) {
		return of(entity) == COMBAT;
	}

	public int maxActive() {
		return PetConfig.get().limits().of(this).inWorld();
	}

	public int maxTotal() {
		return PetConfig.get().limits().of(this).owned();
	}

	@Override
	public String getSerializedName() {
		return name;
	}
}
