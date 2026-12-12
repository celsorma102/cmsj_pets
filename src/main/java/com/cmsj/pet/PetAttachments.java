package com.cmsj.pet;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.roster.PetRecord;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PetAttachments {
	/** On a mob: marks it as a pet. Saved with the mob and synced to clients (needed for interactions and the GUI). */
	public static final AttachmentType<PetData> PET = AttachmentRegistry.create(Cmsj_pets.id("pet"), builder -> builder
			.persistent(PetData.CODEC)
			.syncWith(PetData.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** On a player: every pet they own, active in the world or stored. See {@link com.cmsj.pet.roster.PetRoster}. */
	public static final AttachmentType<List<PetRecord>> ROSTER = AttachmentRegistry.create(Cmsj_pets.id("roster"), builder -> builder
			.persistent(PetRecord.CODEC.listOf())
			.copyOnDeath()
			.initializer(List::of));

	/** On the overworld: pets that died while their owner was offline, removed from the roster when the owner joins. */
	public static final AttachmentType<List<UUID>> DEAD_PETS = AttachmentRegistry.create(Cmsj_pets.id("dead_pets"), builder -> builder
			.persistent(UUIDUtil.CODEC.listOf())
			.initializer(List::of));

	/** On a pet rabbit with the Burrow skill: the items in its chest. See {@link com.cmsj.pet.kind.sustenance.RabbitKind}. */
	public static final AttachmentType<List<ItemStack>> BURROW = AttachmentRegistry.create(Cmsj_pets.id("burrow"),
			builder -> builder.persistent(ItemStack.OPTIONAL_CODEC.listOf()));

	/** On a pet mount with the Saddlebags skill: the items in its bags. See {@link com.cmsj.pet.kind.PetMounts}. */
	public static final AttachmentType<List<ItemStack>> SADDLEBAGS = AttachmentRegistry.create(Cmsj_pets.id("saddlebags"),
			builder -> builder.persistent(ItemStack.OPTIONAL_CODEC.listOf()));

	/** On a mob released by its owner: a short truce with that owner. See {@link Truce}. */
	public static final AttachmentType<Truce> TRUCE = AttachmentRegistry.create(Cmsj_pets.id("truce"), builder -> builder
			.persistent(Truce.CODEC));

	/**
	 * On a pet that is down: ticks left before it is knocked out. Saved, and synced so clients draw it lying down.
	 * See {@link PetDowned}.
	 */
	public static final AttachmentType<Integer> DOWNED = AttachmentRegistry.create(Cmsj_pets.id("downed"), builder -> builder
			.persistent(Codec.INT)
			.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/** On a temporary helper summoned by a skill (Horde, Swarm): game time when it goes away. See {@link PetMinions}. */
	public static final AttachmentType<Long> MINION = AttachmentRegistry.create(Cmsj_pets.id("minion"), builder -> builder
			.persistent(Codec.LONG));

	/** On a pet slime split into small slimes: game time when they join again. See {@link com.cmsj.pet.kind.combat.SlimeSplit}. */
	public static final AttachmentType<Long> SPLIT = AttachmentRegistry.create(Cmsj_pets.id("split"), builder -> builder
			.persistent(Codec.LONG));

	/** On a pet: ability -> game time when it is ready again. Saved with the pet. See {@link com.cmsj.pet.skill.PetCooldowns}. */
	public static final AttachmentType<Map<String, Long>> COOLDOWNS = AttachmentRegistry.create(Cmsj_pets.id("cooldowns"), builder -> builder
			.persistent(Codec.unboundedMap(Codec.STRING, Codec.LONG)));

	/** On a player: the mobs whose bestiary page they unlocked. Kept on death. See {@link com.cmsj.pet.bestiary.PetBestiary}. */
	public static final AttachmentType<List<Identifier>> BESTIARY = AttachmentRegistry.create(Cmsj_pets.id("bestiary"), builder -> builder
			.persistent(Identifier.CODEC.listOf())
			.copyOnDeath());

	private PetAttachments() {
	}

	public static void init() {
		// Loads the class so the attachment types are registered.
	}
}
