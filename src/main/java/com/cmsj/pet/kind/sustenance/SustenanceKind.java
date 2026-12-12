package com.cmsj.pet.kind.sustenance;

import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.kind.PetPassives;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * A sustenance (passive) pet: what it produces, on top of the hooks of its unique abilities. The production itself
 * (pace, hunger, delivery) is the same for all, see {@link PetPassives}.
 */
public abstract class SustenanceKind implements PetKind {
	/** Base range of the auras of the second batch (sniffer, cat, axolotl…), before {@link PetStat#AURA_RANGE}. */
	public static final double AURA = 16.0;
	/** Chance of the extra items that come only now and then (sherds, sea treasures, stews). */
	public static final float EXTRA_CHANCE = 0.35F;

	/** Id of the tree in the data packs, see {@link SkillTrees}. */
	private final String treeId;

	protected SustenanceKind(String treeId) {
		this.treeId = treeId;
	}

	@Override
	public final SkillTree tree() {
		return SkillTrees.get(treeId);
	}

	/** The item it usually produces. */
	public abstract ItemStack common(Mob pet);

	/** The item it sometimes produces, more often with Quality. */
	public abstract ItemStack rare(Mob pet);

	/** Production uniques: items added to each production, or work done when it produces. */
	public void extras(ServerLevel level, Mob pet, List<ItemStack> items) {
	}

	// ---------------------------------------------------------------- helpers of the kinds

	/** {@code base} plus the pet's {@link PetStat#AURA_RANGE}. */
	protected static double aura(Mob pet, double base) {
		return base + PetSkills.stat(pet, PetStat.AURA_RANGE);
	}

	/** {@code ticks} lengthened by the pet's {@link PetStat#BUFF_DURATION}. */
	protected static int duration(Mob pet, int ticks) {
		return Math.round(ticks * (1.0F + PetSkills.stat(pet, PetStat.BUFF_DURATION)));
	}

	/** {@code pet.tickCount + id}: spreads the periodic work of pets over different ticks. */
	protected static int time(Mob pet) {
		return pet.tickCount + pet.getId();
	}

	protected static <T> T pick(Mob pet, List<T> list) {
		return list.get(pet.getRandom().nextInt(list.size()));
	}

	/** An ambient effect: faint particles, like a beacon's. */
	protected static void ambient(LivingEntity entity, Holder<MobEffect> effect, int ticks, int amplifier) {
		entity.addEffect(new MobEffectInstance(effect, ticks, amplifier, true, true));
	}
}
