package com.cmsj.pet.skill;

import com.cmsj.Cmsj_pets;
import com.cmsj.mixin.CreeperAccessor;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetConfig;
import com.cmsj.pet.PetData;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKindRegistry;
import com.cmsj.pet.level.PetProfiles;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Skill points and learned skills.
 * <ul>
 *     <li>A pet has one skill point per level (30 at level 30).</li>
 *     <li>Pets start at half the health and damage of their vanilla mob and gain a share of it with every level,
 *     faster the stronger the mob (its collar tier, see {@link PetConfig.LevelGrowth}); skills come on top.</li>
 *     <li>Arrows and explosions are halved in {@link PetAbilities}, the same as melee damage here.</li>
 * </ul>
 */
public final class PetSkills {
	/** Pets have this share of their vanilla health and damage at level 1. */
	public static double baseShare() {
		return PetConfig.get().levelOneStrength();
	}

	/** The share of the vanilla health and damage this pet has before skills: its level 1 share plus what its levels gave. */
	public static double share(Mob pet) {
		PetData data = Pets.get(pet);
		int level = data == null ? 1 : Math.clamp(data.level(), 1, PetProfiles.get(pet.getType()).maxLevel());
		return baseShare() + (level - 1) * (double) PetConfig.get().levelGrowth().of(PetProfiles.get(pet.getType()).collar());
	}
	private static final Identifier BASE_MODIFIER = Cmsj_pets.id("pet_base");
	private static final Identifier SKILL_MODIFIER = Cmsj_pets.id("skills");
	/** Per-level bonus of earlier versions; removed when a pet loads. */
	private static final Identifier OLD_LEVEL_MODIFIER = Cmsj_pets.id("level");
	private static final List<Holder<Attribute>> HALVED = List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE);
	/** Vanilla creeper fuse, in ticks. */
	private static final int CREEPER_FUSE = 30;

	public enum LearnResult {
		LEARNED, UNKNOWN, MAXED, NO_POINTS, LOCKED
	}

	private PetSkills() {
	}

	public static SkillTree tree(Mob pet) {
		return PetKindRegistry.tree(pet.getType());
	}

	/** Every {@link #MILESTONE_INTERVAL} levels (10, 20, 30) a pet gets one bonus skill point. */
	public static final int MILESTONE_INTERVAL = 10;

	/** 1 point per level, plus 1 per milestone reached. */
	public static int pointsTotal(int level) {
		return Math.max(0, level) + milestonesReached(level);
	}

	public static int milestonesReached(int level) {
		return Math.max(0, level) / MILESTONE_INTERVAL;
	}

	public static boolean isMilestone(int level) {
		return level > 0 && level % MILESTONE_INTERVAL == 0;
	}

	public static int spent(Map<String, Integer> skills) {
		return skills.values().stream().mapToInt(Integer::intValue).sum();
	}

	public static int spentIn(SkillTree tree, Map<String, Integer> skills, SkillBranch branch) {
		int total = 0;
		for (Map.Entry<String, Integer> entry : skills.entrySet()) {
			SkillNode node = tree.node(entry.getKey());
			if (node != null && node.branch() == branch) {
				total += entry.getValue();
			}
		}
		return total;
	}

	public static int available(PetData data) {
		return pointsTotal(data.level()) - spent(data.skills());
	}

	/** Why a rank of {@code node} can or cannot be learned now. Shared by the server and the screen. */
	public static LearnResult check(SkillTree tree, PetData data, @Nullable SkillNode node) {
		if (node == null || tree.node(node.id()) != node) {
			return LearnResult.UNKNOWN;
		}
		if (data.rank(node.id()) >= node.maxRank()) {
			return LearnResult.MAXED;
		}
		if (spentIn(tree, data.skills(), node.branch()) < SkillBranch.pointsForTier(node.tier())) {
			return LearnResult.LOCKED;
		}
		if (available(data) <= 0) {
			return LearnResult.NO_POINTS;
		}
		return LearnResult.LEARNED;
	}

	public static LearnResult learn(Mob pet, String nodeId) {
		PetData data = Pets.get(pet);
		if (data == null) {
			return LearnResult.UNKNOWN;
		}
		SkillTree tree = tree(pet);
		SkillNode node = tree.node(nodeId);
		LearnResult result = check(tree, data, node);
		if (result == LearnResult.LEARNED) {
			Map<String, Integer> skills = new HashMap<>(data.skills());
			skills.merge(nodeId, 1, Integer::sum);
			pet.setAttached(PetAttachments.PET, data.withSkills(skills));
			apply(pet, true);
		}
		return result;
	}

	/** Gives every point back. */
	public static void reset(Mob pet) {
		PetData data = Pets.get(pet);
		if (data != null && !data.skills().isEmpty()) {
			boolean wasCharged = stat(pet, PetStat.CHARGED) > 0.0F;
			pet.setAttached(PetAttachments.PET, data.withSkills(Map.of()));
			if (wasCharged && pet instanceof Creeper creeper) {
				creeper.getEntityData().set(CreeperAccessor.cmsj$poweredData(), false);
			}
			apply(pet, false);
		}
	}

	// ---------------------------------------------------------------- stats

	public static float stat(Mob pet, PetStat stat) {
		PetData data = Pets.get(pet);
		return data == null ? 0.0F : stats(tree(pet), data.skills()).getOrDefault(stat, 0.0F);
	}

	public static Map<PetStat, Float> stats(SkillTree tree, Map<String, Integer> skills) {
		Map<PetStat, Float> totals = new EnumMap<>(PetStat.class);
		for (Map.Entry<String, Integer> entry : skills.entrySet()) {
			SkillNode node = tree.node(entry.getKey());
			if (node == null) {
				continue;
			}
			for (SkillNode.Effect effect : node.effects()) {
				totals.merge(effect.stat(), effect.perRank() * entry.getValue(), Float::sum);
			}
		}
		return totals;
	}

	// ---------------------------------------------------------------- applying

	/**
	 * Applies the base share (level 1 plus the levels' growth), the skill attributes and the mob-specific skills (creeper fuse and charge,
	 * skeleton draw speed). Permanent modifiers, so they are saved with the mob.
	 *
	 * @param healGain heal the pet by the max health it gained
	 */
	public static void apply(Mob pet, boolean healGain) {
		PetData data = Pets.get(pet);
		if (data == null) {
			return;
		}
		float oldMax = pet.getMaxHealth();
		Map<PetStat, Float> stats = stats(tree(pet), data.skills());

		BuiltInRegistries.ATTRIBUTE.listElements().forEach(holder -> {
			AttributeInstance instance = pet.getAttribute(holder);
			if (instance != null) {
				instance.removeModifier(OLD_LEVEL_MODIFIER);
				instance.removeModifier(SKILL_MODIFIER);
			}
		});
		for (Holder<Attribute> attribute : HALVED) {
			AttributeInstance instance = pet.getAttribute(attribute);
			if (instance != null) {
				// A flat cut to the level-1 share of the base value, so skill bonuses added on top stay whole.
				// Max health never goes below the config's floor (tiny mobs such as chickens and snow golems).
				double base = instance.getBaseValue();
				double wanted = base * share(pet);
				if (attribute.equals(Attributes.MAX_HEALTH)) {
					wanted = Math.max(wanted, PetConfig.get().minHealth());
				}
				instance.addOrReplacePermanentModifier(new AttributeModifier(BASE_MODIFIER, wanted - base, AttributeModifier.Operation.ADD_VALUE));
			}
		}
		AttributeInstance reinforcements = pet.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
		if (reinforcements != null) {
			// Pet zombies never call wild zombies for help.
			reinforcements.addOrReplacePermanentModifier(new AttributeModifier(BASE_MODIFIER, -1.0,
					AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		for (PetStat stat : PetStat.values()) {
			float value = stats.getOrDefault(stat, 0.0F);
			AttributeInstance instance = stat.attribute() == null ? null : pet.getAttribute(stat.attribute());
			if (instance != null && value != 0.0F) {
				instance.addOrReplacePermanentModifier(new AttributeModifier(SKILL_MODIFIER, value, stat.operation()));
			}
		}

		if (pet instanceof Creeper creeper) {
			CreeperAccessor accessor = (CreeperAccessor) creeper;
			accessor.cmsj$setMaxSwell(Math.max(5, Math.round(CREEPER_FUSE * (1.0F - stats.getOrDefault(PetStat.FUSE, 0.0F)))));
			if (stats.getOrDefault(PetStat.CHARGED, 0.0F) > 0.0F) {
				creeper.getEntityData().set(CreeperAccessor.cmsj$poweredData(), true);
			}
		}
		if (pet instanceof AbstractSkeleton skeleton) {
			// The skeleton mixin sets the bow interval from DRAW_SPEED every time the weapon goal is rebuilt.
			skeleton.reassessWeaponGoal();
		}

		float newMax = pet.getMaxHealth();
		if (healGain && newMax > oldMax) {
			pet.heal(newMax - oldMax);
		}
		if (pet.getHealth() > newMax) {
			pet.setHealth(newMax);
		}
	}

	/** Takes every modifier of the mod off a mob that stops being a pet. */
	public static void strip(Mob mob) {
		BuiltInRegistries.ATTRIBUTE.listElements().forEach(holder -> {
			AttributeInstance instance = mob.getAttribute(holder);
			if (instance != null) {
				instance.removeModifier(BASE_MODIFIER);
				instance.removeModifier(SKILL_MODIFIER);
				instance.removeModifier(OLD_LEVEL_MODIFIER);
			}
		});
		if (mob instanceof Creeper creeper) {
			((CreeperAccessor) creeper).cmsj$setMaxSwell(CREEPER_FUSE);
		}
		if (mob.getHealth() > mob.getMaxHealth()) {
			mob.setHealth(mob.getMaxHealth());
		}
	}
}
