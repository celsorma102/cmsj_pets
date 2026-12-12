package com.cmsj.pet.kind.mount;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.kind.PetMounts;
import com.cmsj.pet.kind.PetRiders;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.toggleModifier;

/** Skeleton horse: sunken gallop, skeleton cavalry and hard bones. */
public final class SkeletonHorseKind extends MountKind {
	private static final Identifier SUNKEN_ID = Cmsj_pets.id("sunken_gallop");

	public SkeletonHorseKind() {
		super("skeleton_horse");
	}

	@Override
	public void tick(ServerLevel level, Mob horse) {
		ServerPlayer owner = PetMounts.ownerRiding(horse);
		boolean sunken = owner != null && horse.isInWater() && has(horse, PetStat.SUNKEN_GALLOP);
		// Sunken gallop: water doesn't slow it, and its rider breathes.
		toggleModifier(horse, Attributes.WATER_MOVEMENT_EFFICIENCY, SUNKEN_ID, 1.0, AttributeModifier.Operation.ADD_VALUE, sunken);
		if (sunken && horse.tickCount % 20 == 0) {
			effect(owner, MobEffects.WATER_BREATHING, 60, 0);
		}
		// Skeleton cavalry: a skeleton of the owner rides it into the fight.
		PetRiders.jockey(level, horse, has(horse, PetStat.SKELETON_CAVALRY), pet -> pet instanceof AbstractSkeleton);
	}

	/** Hard bones: no Poison, no Wither. */
	@Override
	public boolean resists(Mob horse, MobEffectInstance effect) {
		return has(horse, PetStat.HARD_BONES) && (effect.getEffect().is(MobEffects.POISON) || effect.getEffect().is(MobEffects.WITHER));
	}
}
