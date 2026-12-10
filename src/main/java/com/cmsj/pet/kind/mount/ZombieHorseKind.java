package com.cmsj.pet.kind.mount;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.kind.PetKinds;
import com.cmsj.pet.kind.PetMounts;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.toggleModifier;

/** Zombie horse: tireless stride, rotten pack and carrion feast. */
public final class ZombieHorseKind extends MountKind {
	public static final double PACK_RANGE = 2.0;
	public static final float FEAST_HEAL = 4.0F;
	public static final int FEAST_ABSORPTION_TICKS = 600;
	private static final Identifier TIRELESS_ID = Cmsj_pets.id("tireless_stride");

	public ZombieHorseKind() {
		super("zombie_horse");
	}

	@Override
	public void tick(ServerLevel level, Mob horse) {
		// Tireless stride: soul sand, honey and the like don't slow it.
		toggleModifier(horse, Attributes.MOVEMENT_EFFICIENCY, TIRELESS_ID, 1.0, AttributeModifier.Operation.ADD_VALUE,
				has(horse, PetStat.TIRELESS_STRIDE));
		ServerPlayer owner = PetMounts.ownerRiding(horse);
		if (owner != null && horse.tickCount % 10 == 0 && has(horse, PetStat.ROTTEN_PACK)) {
			rottenPack(level, horse, owner);
		}
	}

	/** Rotten pack: rotten flesh and bones on the way go to the saddlebags, or to the rider. */
	private static void rottenPack(ServerLevel level, Mob horse, ServerPlayer owner) {
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, horse.getBoundingBox().inflate(PACK_RANGE),
				item -> item.isAlive() && !item.hasPickUpDelay() && (item.getItem().is(Items.ROTTEN_FLESH) || item.getItem().is(Items.BONE)))) {
			ItemStack left = PetMounts.stash(horse, item.getItem());
			if (left.isEmpty()) {
				item.discard();
			} else {
				item.setItem(left);
				PetKinds.giveTo(owner, item);
			}
		}
	}

	/** Carrion feast: rotten flesh from the owner heals it and gives Absorption. */
	@Override
	public boolean useItem(ServerPlayer owner, Mob horse, ItemStack stack) {
		if (!stack.is(Items.ROTTEN_FLESH) || !has(horse, PetStat.CARRION_FEAST) || !(horse.level() instanceof ServerLevel level)) {
			return false;
		}
		horse.heal(FEAST_HEAL);
		// Undead ignore Regeneration: the rest of the meal becomes Absorption.
		effect(horse, MobEffects.ABSORPTION, FEAST_ABSORPTION_TICKS, 0);
		level.sendParticles(ParticleTypes.HEART, horse.getX(), horse.getEyeY(), horse.getZ(), 4, 0.4, 0.3, 0.4, 0.0);
		horse.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 0.8F);
		stack.consume(1, owner);
		return true;
	}
}
