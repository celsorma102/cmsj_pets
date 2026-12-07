package com.cmsj.pet.skill;

import com.cmsj.pet.skill.SkillNode.Effect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

import static com.cmsj.pet.skill.SkillBranch.DAMAGE;
import static com.cmsj.pet.skill.SkillBranch.RESISTANCE;
import static com.cmsj.pet.skill.SkillBranch.UTILITY;

/**
 * The skill tree of each kind of pet. Each tree has more ranks than a level 30 pet has points (30),
 * so every pet is built differently.
 */
public final class SkillTrees {
	private static final String KEY = "skill.cmsj_pets.";

	/** Ranged: arrows, control and staying alive at a distance. */
	public static final SkillTree SKELETON = new Builder("skeleton")
			// Damage
			.node("sharp_arrows", DAMAGE, 0, 5, Items.ARROW, PetStat.ARROW_DAMAGE, 0.75F)
			.node("quick_draw", DAMAGE, 1, 3, Items.BOW, PetStat.DRAW_SPEED, 0.1F)
			.node("flame_arrows", DAMAGE, 1, 2, Items.FIRE_CHARGE, PetStat.BURN, 2.0F)
			.node("headshot", DAMAGE, 2, 3, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("hunter_mark", DAMAGE, 2, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("volley", DAMAGE, 3, 1, Items.CROSSBOW, PetStat.VOLLEY, 1.0F)
			// Utility
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("eagle_eyes", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("heavy_arrows", UTILITY, 1, 2, Items.COBWEB, PetStat.SLOW, 1.5F)
			.node("scavenger", UTILITY, 1, 2, Items.BONE, PetStat.SCAVENGER, 0.15F)
			.node("weakening_arrows", UTILITY, 2, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("sentinel", UTILITY, 3, 1, Items.ENDER_EYE, PetStat.HUNTER_SENSE, 1.0F)
			// Resistance
			.node("vigor", RESISTANCE, 0, 5, Items.BONE_BLOCK, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("bone_shield", RESISTANCE, 1, 3, Items.SHIELD, PetStat.PROJECTILE_GUARD, 0.1F)
			.node("dodge", RESISTANCE, 2, 3, Items.FEATHER, PetStat.DODGE, 0.06F)
			.node("fireproof", RESISTANCE, 2, 2, Items.MAGMA_CREAM, PetStat.FIRE_GUARD, 0.2F)
			.node("undead", RESISTANCE, 3, 1, Items.TOTEM_OF_UNDYING, PetStat.UNDYING, 1.0F)
			.build();

	/** Explosive: one big blast, crowd control and a tough shell. */
	public static final SkillTree CREEPER = new Builder("creeper")
			// Damage
			.node("gunpowder", DAMAGE, 0, 5, Items.GUNPOWDER, PetStat.EXPLOSION_DAMAGE, 0.1F)
			.node("bigger_blast", DAMAGE, 1, 2, Items.TNT, PetStat.BLAST_RADIUS, 0.5F)
			.node("short_fuse", DAMAGE, 1, 2, Items.FLINT_AND_STEEL, PetStat.FUSE, 0.15F)
			.node("toxic_cloud", DAMAGE, 2, 2, Items.POISONOUS_POTATO, PetStat.POISON, 2.0F)
			.node("critical_blast", DAMAGE, 2, 2, Items.FIRE_CHARGE, PetStat.CRIT_CHANCE, 0.1F)
			.node("charged", DAMAGE, 3, 1, Items.TRIDENT, PetStat.CHARGED, 1.0F)
			// Utility
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("quick_recharge", UTILITY, 0, 3, Items.CLOCK, PetStat.RECHARGE, 0.12F)
			.node("shockwave", UTILITY, 1, 2, Items.PISTON, PetStat.SHOCKWAVE, 0.6F)
			.node("stun", UTILITY, 1, 2, Items.SLIME_BALL, PetStat.STUN, 1.0F)
			.node("flare", UTILITY, 2, 2, Items.GLOWSTONE_DUST, PetStat.MARK, 0.08F)
			.node("healing_blast", UTILITY, 3, 1, Items.HONEY_BOTTLE, PetStat.HEALING_BLAST, 4.0F)
			// Resistance
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("blast_shell", RESISTANCE, 1, 2, Items.OBSIDIAN, PetStat.BLAST_GUARD, 0.2F)
			.node("dodge", RESISTANCE, 2, 3, Items.FEATHER, PetStat.DODGE, 0.06F)
			.node("thorns", RESISTANCE, 2, 2, Items.CACTUS, PetStat.THORNS, 0.15F)
			.node("last_spark", RESISTANCE, 3, 1, Items.FIREWORK_STAR, PetStat.LAST_SPARK, 1.0F)
			.build();

	/** Melee, for every pet without a tree of its own. */
	public static final SkillTree FIGHTER = new Builder("fighter")
			// Damage
			.node("strength", DAMAGE, 0, 5, Items.IRON_SWORD, PetStat.ATTACK_DAMAGE, 1.5F)
			.node("critical_hit", DAMAGE, 1, 3, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("fury", DAMAGE, 1, 2, Items.BLAZE_POWDER, PetStat.FURY, 0.1F)
			.node("lifesteal", DAMAGE, 2, 3, Items.REDSTONE, PetStat.LIFESTEAL, 0.05F)
			.node("executioner", DAMAGE, 3, 1, Items.DIAMOND_AXE, PetStat.EXECUTE, 0.4F)
			// Utility
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("keen_nose", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("crippling_blows", UTILITY, 1, 2, Items.COBWEB, PetStat.SLOW, 1.5F)
			.node("weakening_blows", UTILITY, 1, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("mark_prey", UTILITY, 2, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("war_cry", UTILITY, 3, 1, Items.GOAT_HORN, PetStat.WAR_CRY, 1.0F)
			// Resistance
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("steadfast", RESISTANCE, 1, 3, Items.ANVIL, PetStat.KNOCKBACK_RESISTANCE, 0.1F)
			.node("dodge", RESISTANCE, 2, 3, Items.FEATHER, PetStat.DODGE, 0.06F)
			.node("thorns", RESISTANCE, 2, 2, Items.CACTUS, PetStat.THORNS, 0.15F)
			.node("unyielding", RESISTANCE, 3, 1, Items.TOTEM_OF_UNDYING, PetStat.UNDYING, 1.0F)
			.build();

	/** Pack hunter: bites, hunts with the other pets and guards its owner. */
	public static final SkillTree WOLF = new Builder("wolf")
			.node("bite", DAMAGE, 0, 5, Items.BONE, PetStat.ATTACK_DAMAGE, 1.5F)
			.node("critical_hit", DAMAGE, 1, 3, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("pack_hunter", DAMAGE, 1, 2, Items.LEAD, PetStat.PACK, 0.08F)
			.node("lifesteal", DAMAGE, 2, 3, Items.REDSTONE, PetStat.LIFESTEAL, 0.05F)
			.node("executioner", DAMAGE, 2, 2, Items.DIAMOND_AXE, PetStat.EXECUTE, 0.2F)
			.node("alpha_howl", DAMAGE, 3, 1, Items.GOAT_HORN, PetStat.HOWL, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("keen_nose", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("crippling_blows", UTILITY, 1, 2, Items.COBWEB, PetStat.SLOW, 1.5F)
			.node("mark_prey", UTILITY, 1, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("weakening_blows", UTILITY, 2, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("guardian", UTILITY, 3, 1, Items.SHIELD, PetStat.GUARDIAN, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("steadfast", RESISTANCE, 1, 3, Items.ANVIL, PetStat.KNOCKBACK_RESISTANCE, 0.1F)
			.node("dodge", RESISTANCE, 2, 3, Items.FEATHER, PetStat.DODGE, 0.06F)
			.node("thick_fur", RESISTANCE, 2, 2, Items.LEATHER, PetStat.DAMAGE_GUARD, 0.05F)
			.node("loyalty", RESISTANCE, 3, 1, Items.NAME_TAG, PetStat.LOYALTY, 1.0F)
			.build();

	/** Relentless melee: a horde that feeds its master and shrugs off ailments. */
	public static final SkillTree ZOMBIE = new Builder("zombie")
			.node("strength", DAMAGE, 0, 5, Items.IRON_SWORD, PetStat.ATTACK_DAMAGE, 1.5F)
			.node("critical_hit", DAMAGE, 1, 3, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("fury", DAMAGE, 1, 2, Items.BLAZE_POWDER, PetStat.FURY, 0.1F)
			.node("lifesteal", DAMAGE, 2, 3, Items.REDSTONE, PetStat.LIFESTEAL, 0.05F)
			.node("rotten_bite", DAMAGE, 2, 2, Items.ROTTEN_FLESH, PetStat.POISON, 2.0F)
			.node("horde", DAMAGE, 3, 1, Items.ZOMBIE_HEAD, PetStat.HORDE, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("keen_nose", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("crippling_blows", UTILITY, 1, 2, Items.COBWEB, PetStat.SLOW, 1.5F)
			.node("weakening_blows", UTILITY, 1, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("mark_prey", UTILITY, 2, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("feast", UTILITY, 3, 1, Items.BREAD, PetStat.FEAST, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("steadfast", RESISTANCE, 1, 3, Items.ANVIL, PetStat.KNOCKBACK_RESISTANCE, 0.1F)
			.node("dodge", RESISTANCE, 2, 3, Items.FEATHER, PetStat.DODGE, 0.06F)
			.node("thorns", RESISTANCE, 2, 2, Items.CACTUS, PetStat.THORNS, 0.15F)
			.node("resilient", RESISTANCE, 3, 1, Items.MILK_BUCKET, PetStat.RESILIENT, 1.0F)
			.build();

	/** Ambusher: venom, webs and a cocoon to hide in. */
	public static final SkillTree SPIDER = new Builder("spider")
			.node("fangs", DAMAGE, 0, 5, Items.SPIDER_EYE, PetStat.ATTACK_DAMAGE, 1.5F)
			.node("venom", DAMAGE, 1, 3, Items.POISONOUS_POTATO, PetStat.POISON, 2.0F)
			.node("critical_hit", DAMAGE, 1, 2, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("executioner", DAMAGE, 2, 3, Items.DIAMOND_AXE, PetStat.EXECUTE, 0.15F)
			.node("fury", DAMAGE, 2, 2, Items.BLAZE_POWDER, PetStat.FURY, 0.1F)
			.node("ambush", DAMAGE, 3, 1, Items.INK_SAC, PetStat.AMBUSH, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("keen_nose", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("crippling_blows", UTILITY, 1, 2, Items.SLIME_BALL, PetStat.SLOW, 1.5F)
			.node("weakening_blows", UTILITY, 1, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("mark_prey", UTILITY, 2, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("web", UTILITY, 3, 1, Items.COBWEB, PetStat.WEB, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("dodge", RESISTANCE, 1, 3, Items.FEATHER, PetStat.DODGE, 0.06F)
			.node("thorns", RESISTANCE, 2, 2, Items.CACTUS, PetStat.THORNS, 0.15F)
			.node("projectile_ward", RESISTANCE, 2, 3, Items.TURTLE_SCUTE, PetStat.PROJECTILE_GUARD, 0.1F)
			.node("cocoon", RESISTANCE, 3, 1, Items.STRING, PetStat.COCOON, 1.0F)
			.build();

	/** Fire artillery that warms its owner. */
	public static final SkillTree BLAZE = new Builder("blaze")
			.node("fireball", DAMAGE, 0, 5, Items.BLAZE_ROD, PetStat.ARROW_DAMAGE, 0.75F)
			.node("critical_hit", DAMAGE, 1, 3, Items.GLOWSTONE_DUST, PetStat.CRIT_CHANCE, 0.08F)
			.node("searing", DAMAGE, 1, 2, Items.MAGMA_CREAM, PetStat.BURN, 2.0F)
			.node("executioner", DAMAGE, 2, 3, Items.DIAMOND_AXE, PetStat.EXECUTE, 0.15F)
			.node("fury", DAMAGE, 2, 2, Items.BLAZE_POWDER, PetStat.FURY, 0.1F)
			.node("inferno", DAMAGE, 3, 1, Items.FIRE_CHARGE, PetStat.INFERNO, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("eagle_eyes", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("smoke_screen", UTILITY, 1, 2, Items.CAMPFIRE, PetStat.SLOW, 1.5F)
			.node("ash", UTILITY, 1, 2, Items.GUNPOWDER, PetStat.WEAKEN, 2.0F)
			.node("hunter_mark", UTILITY, 2, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("fire_blessing", UTILITY, 3, 1, Items.LAVA_BUCKET, PetStat.FIRE_BLESSING, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("projectile_ward", RESISTANCE, 1, 3, Items.SHIELD, PetStat.PROJECTILE_GUARD, 0.1F)
			.node("dodge", RESISTANCE, 2, 3, Items.FEATHER, PetStat.DODGE, 0.06F)
			.node("thorns", RESISTANCE, 2, 2, Items.CACTUS, PetStat.THORNS, 0.15F)
			.node("flame_shield", RESISTANCE, 3, 1, Items.MAGMA_BLOCK, PetStat.FLAME_SHIELD, 1.0F)
			.build();

	/** Wind caster: pushes, lifts and keeps its owner off the ground damage. */
	public static final SkillTree BREEZE = new Builder("breeze")
			.node("gale", DAMAGE, 0, 5, Items.WIND_CHARGE, PetStat.ARROW_DAMAGE, 0.75F)
			.node("critical_hit", DAMAGE, 1, 3, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("strong_gust", DAMAGE, 1, 2, Items.PISTON, PetStat.SHOCKWAVE, 0.6F)
			.node("executioner", DAMAGE, 2, 3, Items.DIAMOND_AXE, PetStat.EXECUTE, 0.15F)
			.node("hunter_mark", DAMAGE, 2, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("cyclone", DAMAGE, 3, 1, Items.BREEZE_ROD, PetStat.CYCLONE, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("eagle_eyes", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("downdraft", UTILITY, 1, 2, Items.COBWEB, PetStat.SLOW, 1.5F)
			.node("vertigo", UTILITY, 1, 2, Items.SLIME_BALL, PetStat.STUN, 1.0F)
			.node("thin_air", UTILITY, 2, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("updraft", UTILITY, 3, 1, Items.PHANTOM_MEMBRANE, PetStat.UPDRAFT, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("steadfast", RESISTANCE, 1, 3, Items.ANVIL, PetStat.KNOCKBACK_RESISTANCE, 0.1F)
			.node("dodge", RESISTANCE, 2, 3, Items.FEATHER, PetStat.DODGE, 0.06F)
			.node("fireproof", RESISTANCE, 2, 2, Items.MAGMA_CREAM, PetStat.FIRE_GUARD, 0.2F)
			.node("gust_guard", RESISTANCE, 3, 1, Items.HEAVY_CORE, PetStat.GUST_GUARD, 1.0F)
			.build();

	/** Potion support: curses enemies and keeps the team alive. */
	public static final SkillTree WITCH = new Builder("witch")
			.node("potency", DAMAGE, 0, 5, Items.GLOWSTONE_DUST, PetStat.MAGIC_DAMAGE, 0.1F)
			.node("critical_hit", DAMAGE, 1, 3, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("toxic_brew", DAMAGE, 1, 2, Items.SPIDER_EYE, PetStat.POISON, 2.0F)
			.node("executioner", DAMAGE, 2, 3, Items.DIAMOND_AXE, PetStat.EXECUTE, 0.15F)
			.node("hunter_mark", DAMAGE, 2, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("corrosion", DAMAGE, 3, 1, Items.WITHER_ROSE, PetStat.CORROSION, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("eagle_eyes", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("sticky_brew", UTILITY, 1, 2, Items.SLIME_BALL, PetStat.SLOW, 1.5F)
			.node("vertigo", UTILITY, 1, 2, Items.PUFFERFISH, PetStat.STUN, 1.0F)
			.node("hex", UTILITY, 2, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("healer", UTILITY, 3, 1, Items.GOLDEN_CARROT, PetStat.HEALER, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("projectile_ward", RESISTANCE, 1, 3, Items.SHIELD, PetStat.PROJECTILE_GUARD, 0.1F)
			.node("dodge", RESISTANCE, 2, 3, Items.FEATHER, PetStat.DODGE, 0.06F)
			.node("thorns", RESISTANCE, 2, 2, Items.CACTUS, PetStat.THORNS, 0.15F)
			.node("elixir", RESISTANCE, 3, 1, Items.EXPERIENCE_BOTTLE, PetStat.ELIXIR, 1.0F)
			.build();

	/** Stinger with a hive mind: swarms, crops and honey. */
	public static final SkillTree BEE = new Builder("bee")
			.node("sharp_stinger", DAMAGE, 0, 5, Items.HONEYCOMB, PetStat.ATTACK_DAMAGE, 1.5F)
			.node("venom", DAMAGE, 1, 3, Items.POISONOUS_POTATO, PetStat.POISON, 2.0F)
			.node("regrowth", DAMAGE, 1, 2, Items.BONE_MEAL, PetStat.STINGER, 0.25F)
			.node("critical_hit", DAMAGE, 2, 3, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("fury", DAMAGE, 2, 2, Items.BLAZE_POWDER, PetStat.FURY, 0.1F)
			.node("swarm", DAMAGE, 3, 1, Items.BEEHIVE, PetStat.SWARM, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("keen_nose", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("sticky_honey", UTILITY, 1, 2, Items.HONEY_BLOCK, PetStat.SLOW, 1.5F)
			.node("mark_prey", UTILITY, 1, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("weakening_blows", UTILITY, 2, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("pollinator", UTILITY, 3, 1, Items.SUNFLOWER, PetStat.POLLINATOR, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("dodge", RESISTANCE, 1, 3, Items.FEATHER, PetStat.DODGE, 0.06F)
			.node("thorns", RESISTANCE, 2, 2, Items.CACTUS, PetStat.THORNS, 0.15F)
			.node("projectile_ward", RESISTANCE, 2, 3, Items.SHIELD, PetStat.PROJECTILE_GUARD, 0.1F)
			.node("honey_aura", RESISTANCE, 3, 1, Items.HONEY_BOTTLE, PetStat.HONEY_AURA, 1.0F)
			.build();

	/** Collector and trickster: brings items and loot home. */
	public static final SkillTree FOX = new Builder("fox")
			.node("quick_bite", DAMAGE, 0, 5, Items.SWEET_BERRIES, PetStat.ATTACK_DAMAGE, 1.5F)
			.node("critical_hit", DAMAGE, 1, 3, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("fury", DAMAGE, 1, 2, Items.BLAZE_POWDER, PetStat.FURY, 0.1F)
			.node("executioner", DAMAGE, 2, 3, Items.DIAMOND_AXE, PetStat.EXECUTE, 0.15F)
			.node("lifesteal", DAMAGE, 2, 2, Items.REDSTONE, PetStat.LIFESTEAL, 0.05F)
			.node("plunder", DAMAGE, 3, 1, Items.EMERALD, PetStat.PLUNDER, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("forager", UTILITY, 0, 3, Items.CHEST, PetStat.COLLECT_RADIUS, 2.0F)
			.node("keen_nose", UTILITY, 1, 2, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("crippling_blows", UTILITY, 1, 2, Items.COBWEB, PetStat.SLOW, 1.5F)
			.node("mark_prey", UTILITY, 2, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("lucky_find", UTILITY, 3, 1, Items.RAW_GOLD, PetStat.LUCKY_FIND, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("dodge", RESISTANCE, 1, 3, Items.FEATHER, PetStat.DODGE, 0.06F)
			.node("thick_fur", RESISTANCE, 2, 2, Items.LEATHER, PetStat.DAMAGE_GUARD, 0.05F)
			.node("projectile_ward", RESISTANCE, 2, 3, Items.SHIELD, PetStat.PROJECTILE_GUARD, 0.1F)
			.node("trickster", RESISTANCE, 3, 1, Items.RABBIT_FOOT, PetStat.TRICKSTER, 1.0F)
			.build();

	/** Musical helper: sharp notes, a magnet for items and a calming song. */
	public static final SkillTree ALLAY = new Builder("allay")
			.node("sharp_note", DAMAGE, 0, 5, Items.NOTE_BLOCK, PetStat.NOTE_DAMAGE, 0.6F)
			.node("critical_hit", DAMAGE, 1, 3, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("potency", DAMAGE, 1, 2, Items.GLOWSTONE_DUST, PetStat.MAGIC_DAMAGE, 0.1F)
			.node("executioner", DAMAGE, 2, 3, Items.DIAMOND_AXE, PetStat.EXECUTE, 0.15F)
			.node("vertigo", DAMAGE, 2, 2, Items.SLIME_BALL, PetStat.STUN, 1.0F)
			.node("symphony", DAMAGE, 3, 1, Items.JUKEBOX, PetStat.SYMPHONY, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("eagle_eyes", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("slowing_note", UTILITY, 1, 2, Items.COBWEB, PetStat.SLOW, 1.5F)
			.node("hex", UTILITY, 1, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("hunter_mark", UTILITY, 2, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("magnet", UTILITY, 3, 1, Items.HOPPER, PetStat.MAGNET, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("dodge", RESISTANCE, 1, 3, Items.FEATHER, PetStat.DODGE, 0.06F)
			.node("projectile_ward", RESISTANCE, 2, 3, Items.SHIELD, PetStat.PROJECTILE_GUARD, 0.1F)
			.node("fireproof", RESISTANCE, 2, 2, Items.MAGMA_CREAM, PetStat.FIRE_GUARD, 0.2F)
			.node("lullaby", RESISTANCE, 3, 1, Items.AMETHYST_SHARD, PetStat.LULLABY, 1.0F)
			.build();

	/** Arctic bruiser: heavy blows, ice paths and a fierce protector. */
	public static final SkillTree POLAR_BEAR = new Builder("polar_bear")
			.node("claws", DAMAGE, 0, 5, Items.COD, PetStat.ATTACK_DAMAGE, 1.5F)
			.node("critical_hit", DAMAGE, 1, 3, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("fury", DAMAGE, 1, 2, Items.BLAZE_POWDER, PetStat.FURY, 0.1F)
			.node("lifesteal", DAMAGE, 2, 3, Items.REDSTONE, PetStat.LIFESTEAL, 0.05F)
			.node("executioner", DAMAGE, 2, 2, Items.DIAMOND_AXE, PetStat.EXECUTE, 0.2F)
			.node("maul", DAMAGE, 3, 1, Items.MACE, PetStat.MAUL, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("keen_nose", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("chilling_claws", UTILITY, 1, 2, Items.SNOWBALL, PetStat.SLOW, 1.5F)
			.node("weakening_blows", UTILITY, 1, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("mark_prey", UTILITY, 2, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("frost_walk", UTILITY, 3, 1, Items.BLUE_ICE, PetStat.FROST_WALK, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("steadfast", RESISTANCE, 1, 3, Items.ANVIL, PetStat.KNOCKBACK_RESISTANCE, 0.1F)
			.node("thick_fur", RESISTANCE, 2, 3, Items.LEATHER, PetStat.DAMAGE_GUARD, 0.05F)
			.node("thorns", RESISTANCE, 2, 2, Items.CACTUS, PetStat.THORNS, 0.15F)
			.node("protective_instinct", RESISTANCE, 3, 1, Items.SHIELD, PetStat.PROTECTIVE_INSTINCT, 1.0F)
			.build();

	/** Village guardian: heavy fists, draws the monsters' anger and hardens when hurt. */
	public static final SkillTree IRON_GOLEM = new Builder("iron_golem")
			.node("iron_fists", DAMAGE, 0, 5, Items.IRON_INGOT, PetStat.ATTACK_DAMAGE, 1.5F)
			.node("critical_hit", DAMAGE, 1, 3, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("executioner", DAMAGE, 1, 2, Items.DIAMOND_AXE, PetStat.EXECUTE, 0.15F)
			.node("lifesteal", DAMAGE, 2, 3, Items.REDSTONE, PetStat.LIFESTEAL, 0.05F)
			.node("fury", DAMAGE, 2, 2, Items.BLAZE_POWDER, PetStat.FURY, 0.1F)
			.node("seismic_slam", DAMAGE, 3, 1, Items.HEAVY_CORE, PetStat.SEISMIC_SLAM, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("keen_eye", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("stunning_blows", UTILITY, 1, 2, Items.ANVIL, PetStat.STUN, 1.0F)
			.node("weakening_blows", UTILITY, 1, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("mark_prey", UTILITY, 2, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("taunt", UTILITY, 3, 1, Items.POPPY, PetStat.TAUNT, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 4.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("steadfast", RESISTANCE, 1, 3, Items.IRON_BARS, PetStat.KNOCKBACK_RESISTANCE, 0.1F)
			.node("thorns", RESISTANCE, 2, 2, Items.CACTUS, PetStat.THORNS, 0.15F)
			.node("blast_ward", RESISTANCE, 2, 3, Items.TNT, PetStat.BLAST_GUARD, 0.1F)
			.node("iron_skin", RESISTANCE, 3, 1, Items.IRON_BLOCK, PetStat.IRON_SKIN, 1.0F)
			.build();

	/** Snow gunner: its snowballs hurt as a pet, come in volleys and freeze. */
	public static final SkillTree SNOW_GOLEM = new Builder("snow_golem")
			.node("packed_snow", DAMAGE, 0, 5, Items.SNOWBALL, PetStat.ARROW_DAMAGE, 0.5F)
			.node("critical_hit", DAMAGE, 1, 3, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("executioner", DAMAGE, 1, 2, Items.DIAMOND_AXE, PetStat.EXECUTE, 0.15F)
			.node("fury", DAMAGE, 2, 2, Items.BLAZE_POWDER, PetStat.FURY, 0.1F)
			.node("knockback_shot", DAMAGE, 2, 3, Items.PISTON, PetStat.SHOCKWAVE, 0.4F)
			.node("blizzard", DAMAGE, 3, 1, Items.POWDER_SNOW_BUCKET, PetStat.BLIZZARD, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("keen_eye", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("chilling_shot", UTILITY, 1, 2, Items.ICE, PetStat.SLOW, 1.5F)
			.node("weakening_shot", UTILITY, 1, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("mark_prey", UTILITY, 2, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("deep_freeze", UTILITY, 3, 1, Items.BLUE_ICE, PetStat.DEEP_FREEZE, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("dodge", RESISTANCE, 1, 3, Items.FEATHER, PetStat.DODGE, 0.06F)
			.node("fireproof", RESISTANCE, 2, 2, Items.MAGMA_CREAM, PetStat.FIRE_GUARD, 0.2F)
			.node("projectile_ward", RESISTANCE, 2, 3, Items.TURTLE_SCUTE, PetStat.PROJECTILE_GUARD, 0.1F)
			.node("cold_heart", RESISTANCE, 3, 1, Items.CARVED_PUMPKIN, PetStat.COLD_HEART, 1.0F)
			.build();

	/** Small and venomous: always poisons, brings its brood and shields its owner from poison. */
	public static final SkillTree CAVE_SPIDER = new Builder("cave_spider")
			.node("fangs", DAMAGE, 0, 5, Items.SPIDER_EYE, PetStat.ATTACK_DAMAGE, 1.0F)
			.node("venom", DAMAGE, 1, 3, Items.POISONOUS_POTATO, PetStat.POISON, 2.0F)
			.node("critical_hit", DAMAGE, 1, 2, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("executioner", DAMAGE, 2, 3, Items.DIAMOND_AXE, PetStat.EXECUTE, 0.15F)
			.node("lifesteal", DAMAGE, 2, 2, Items.REDSTONE, PetStat.LIFESTEAL, 0.05F)
			.node("neurotoxin", DAMAGE, 3, 1, Items.PUFFERFISH, PetStat.NEUROTOXIN, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.08F)
			.node("keen_nose", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("crippling_blows", UTILITY, 1, 2, Items.COBWEB, PetStat.SLOW, 1.5F)
			.node("weakening_blows", UTILITY, 1, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("mark_prey", UTILITY, 2, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("brood", UTILITY, 3, 1, Items.SPAWNER, PetStat.BROOD, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("dodge", RESISTANCE, 1, 3, Items.FEATHER, PetStat.DODGE, 0.08F)
			.node("thorns", RESISTANCE, 2, 2, Items.CACTUS, PetStat.THORNS, 0.15F)
			.node("projectile_ward", RESISTANCE, 2, 3, Items.TURTLE_SCUTE, PetStat.PROJECTILE_GUARD, 0.1F)
			.node("antivenom", RESISTANCE, 3, 1, Items.MILK_BUCKET, PetStat.ANTIVENOM, 1.0F)
			.build();

	/** Nether swordsman: its Wither grows with each hit, it takes heads and guards its owner's soul. */
	public static final SkillTree WITHER_SKELETON = new Builder("wither_skeleton")
			.node("black_blade", DAMAGE, 0, 5, Items.STONE_SWORD, PetStat.ATTACK_DAMAGE, 1.5F)
			.node("critical_hit", DAMAGE, 1, 3, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("executioner", DAMAGE, 1, 2, Items.DIAMOND_AXE, PetStat.EXECUTE, 0.2F)
			.node("lifesteal", DAMAGE, 2, 3, Items.REDSTONE, PetStat.LIFESTEAL, 0.05F)
			.node("fury", DAMAGE, 2, 2, Items.BLAZE_POWDER, PetStat.FURY, 0.1F)
			.node("decay", DAMAGE, 3, 1, Items.WITHER_ROSE, PetStat.DECAY, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("keen_eye", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("searing_blade", UTILITY, 1, 2, Items.FIRE_CHARGE, PetStat.BURN, 2.0F)
			.node("weakening_blows", UTILITY, 1, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("mark_prey", UTILITY, 2, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("skull_collector", UTILITY, 3, 1, Items.WITHER_SKELETON_SKULL, PetStat.SKULL_COLLECTOR, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("steadfast", RESISTANCE, 1, 3, Items.ANVIL, PetStat.KNOCKBACK_RESISTANCE, 0.1F)
			.node("thorns", RESISTANCE, 2, 2, Items.CACTUS, PetStat.THORNS, 0.15F)
			.node("blast_ward", RESISTANCE, 2, 3, Items.TNT, PetStat.BLAST_GUARD, 0.1F)
			.node("soul_shield", RESISTANCE, 3, 1, Items.SOUL_LANTERN, PetStat.SOUL_SHIELD, 1.0F)
			.build();

	/** Assassin from the End: blinks behind its prey and keeps the owner's things in the void. */
	public static final SkillTree ENDERMAN = new Builder("enderman")
			.node("void_strike", DAMAGE, 0, 5, Items.ENDER_PEARL, PetStat.ATTACK_DAMAGE, 1.5F)
			.node("critical_hit", DAMAGE, 1, 3, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("executioner", DAMAGE, 1, 2, Items.DIAMOND_AXE, PetStat.EXECUTE, 0.15F)
			.node("lifesteal", DAMAGE, 2, 3, Items.REDSTONE, PetStat.LIFESTEAL, 0.05F)
			.node("fury", DAMAGE, 2, 2, Items.BLAZE_POWDER, PetStat.FURY, 0.1F)
			.node("shadow_step", DAMAGE, 3, 1, Items.CHORUS_FRUIT, PetStat.SHADOW_STEP, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("far_sight", UTILITY, 0, 3, Items.ENDER_EYE, PetStat.FOLLOW_RANGE, 4.0F)
			.node("crippling_blows", UTILITY, 1, 2, Items.COBWEB, PetStat.SLOW, 1.5F)
			.node("weakening_blows", UTILITY, 1, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("mark_prey", UTILITY, 2, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("void_pocket", UTILITY, 3, 1, Items.ENDER_CHEST, PetStat.VOID_POCKET, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("dodge", RESISTANCE, 1, 3, Items.FEATHER, PetStat.DODGE, 0.06F)
			.node("thorns", RESISTANCE, 2, 2, Items.CACTUS, PetStat.THORNS, 0.15F)
			.node("fireproof", RESISTANCE, 2, 2, Items.MAGMA_CREAM, PetStat.FIRE_GUARD, 0.2F)
			.node("rain_ward", RESISTANCE, 3, 1, Items.SPONGE, PetStat.RAIN_WARD, 1.0F)
			.build();

	/** Bouncing blob: crushes, splits and sticks to whoever hits it. */
	public static final SkillTree SLIME = new Builder("slime")
			.node("heavy_body", DAMAGE, 0, 5, Items.HEAVY_WEIGHTED_PRESSURE_PLATE, PetStat.ATTACK_DAMAGE, 1.5F)
			.node("critical_hit", DAMAGE, 1, 3, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("acid", DAMAGE, 1, 2, Items.POISONOUS_POTATO, PetStat.POISON, 2.0F)
			.node("executioner", DAMAGE, 2, 3, Items.DIAMOND_AXE, PetStat.EXECUTE, 0.15F)
			.node("fury", DAMAGE, 2, 2, Items.BLAZE_POWDER, PetStat.FURY, 0.1F)
			.node("crush", DAMAGE, 3, 1, Items.SLIME_BLOCK, PetStat.CRUSH, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("keen_nose", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("sticky_goo", UTILITY, 1, 2, Items.HONEY_BOTTLE, PetStat.SLOW, 1.5F)
			.node("mark_prey", UTILITY, 1, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("weakening_blows", UTILITY, 2, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("split", UTILITY, 3, 1, Items.SLIME_BALL, PetStat.SPLIT, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("steadfast", RESISTANCE, 1, 3, Items.ANVIL, PetStat.KNOCKBACK_RESISTANCE, 0.1F)
			.node("dodge", RESISTANCE, 2, 3, Items.FEATHER, PetStat.DODGE, 0.06F)
			.node("gelatin", RESISTANCE, 2, 2, Items.DYE.lime(), PetStat.DAMAGE_GUARD, 0.05F)
			.node("sticky_body", RESISTANCE, 3, 1, Items.HONEY_BLOCK, PetStat.STICKY_BODY, 1.0F)
			.build();

	/** Dark caster: fangs from the ground, a legion of vexes and a pact against death. */
	public static final SkillTree EVOKER = new Builder("evoker")
			.node("dark_magic", DAMAGE, 0, 5, Items.ENCHANTED_BOOK, PetStat.MAGIC_DAMAGE, 0.1F)
			.node("critical_hit", DAMAGE, 1, 3, Items.FLINT, PetStat.CRIT_CHANCE, 0.08F)
			.node("executioner", DAMAGE, 1, 2, Items.DIAMOND_AXE, PetStat.EXECUTE, 0.15F)
			.node("hunter_mark", DAMAGE, 2, 2, Items.SPECTRAL_ARROW, PetStat.MARK, 0.08F)
			.node("toxic_brew", DAMAGE, 2, 3, Items.SPIDER_EYE, PetStat.POISON, 2.0F)
			.node("fang_storm", DAMAGE, 3, 1, Items.POINTED_DRIPSTONE, PetStat.FANG_STORM, 1.0F)
			.node("agility", UTILITY, 0, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
			.node("eagle_eyes", UTILITY, 0, 3, Items.SPYGLASS, PetStat.FOLLOW_RANGE, 4.0F)
			.node("binding_spell", UTILITY, 1, 2, Items.COBWEB, PetStat.SLOW, 1.5F)
			.node("hex", UTILITY, 1, 2, Items.FERMENTED_SPIDER_EYE, PetStat.WEAKEN, 2.0F)
			.node("vertigo", UTILITY, 2, 2, Items.PUFFERFISH, PetStat.STUN, 1.0F)
			.node("legion", UTILITY, 3, 1, Items.IRON_SWORD, PetStat.LEGION, 1.0F)
			.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
			.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
			.node("regeneration", RESISTANCE, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
			.node("projectile_ward", RESISTANCE, 1, 3, Items.SHIELD, PetStat.PROJECTILE_GUARD, 0.1F)
			.node("dodge", RESISTANCE, 2, 3, Items.FEATHER, PetStat.DODGE, 0.06F)
			.node("thorns", RESISTANCE, 2, 2, Items.CACTUS, PetStat.THORNS, 0.15F)
			.node("undying_pact", RESISTANCE, 3, 1, Items.TOTEM_OF_UNDYING, PetStat.UNDYING_PACT, 1.0F)
			.build();

	// ---------------------------------------------------------------- mounts

	/** Warhorse: gallops, tramples and guards its rider. */
	public static final SkillTree HORSE = new Builder("horse").mount(
			"stride", Items.SUGAR, PetStat.SPEED, 0.05F, "leap", Items.GOLDEN_CARROT, PetStat.JUMP, 0.08F,
			"gallop", Items.SADDLE, PetStat.GALLOP,
			"trample", Items.IRON_HORSE_ARMOR, PetStat.TRAMPLE,
			"rider_guard", Items.DIAMOND_HORSE_ARMOR, PetStat.RIDER_GUARD).build();

	/** Donkey and mule: the pack animal. */
	public static final SkillTree DONKEY = new Builder("donkey").mount(
			"stride", Items.SUGAR, PetStat.SPEED, 0.05F, "leap", Items.GOLDEN_CARROT, PetStat.JUMP, 0.08F,
			"caravan", Items.LEAD, PetStat.CARAVAN,
			"deep_bags", Items.CHEST, PetStat.DEEP_BAGS,
			"stubborn_kick", Items.IRON_BOOTS, PetStat.STUBBORN_KICK).build();

	/** Trekking companion that spits at threats. */
	public static final SkillTree LLAMA = new Builder("llama").mount(
			"stride", Items.SUGAR, PetStat.SPEED, 0.05F, "leap", Items.GOLDEN_CARROT, PetStat.JUMP, 0.08F,
			"trek", Items.SADDLE, PetStat.TREK,
			"spit_guard", Items.SLIME_BALL, PetStat.SPIT_GUARD,
			"thick_wool", Items.WOOL.white(), PetStat.THICK_WOOL).build();

	/** Desert traveller for two. */
	public static final SkillTree CAMEL = new Builder("camel").mount(
			"stride", Items.SUGAR, PetStat.SPEED, 0.05F, "leap", Items.GOLDEN_CARROT, PetStat.JUMP, 0.08F,
			"dune_runner", Items.SAND, PetStat.DUNE_RUNNER,
			"oasis", Items.CACTUS, PetStat.OASIS,
			"sandstorm", Items.SUSPICIOUS_SAND, PetStat.SANDSTORM).build();

	/** Flying base for the whole group. */
	public static final SkillTree HAPPY_GHAST = new Builder("happy_ghast").mount(
			"wingbeat", Items.ELYTRA, PetStat.FLY_SPEED, 0.06F, "lift", Items.PHANTOM_MEMBRANE, PetStat.FLY_SPEED, 0.05F,
			"tailwind", Items.WIND_CHARGE, PetStat.TAILWIND,
			"cloud_dock", Items.HARNESS.white(), PetStat.CLOUD_DOCK,
			"ghast_guard", Items.FIRE_CHARGE, PetStat.GHAST_GUARD).build();

	// ---------------------------------------------------------------- sustenance (passive) pets

	/** Healer of the group. */
	public static final SkillTree COW = new Builder("cow").sustenance(
			"enchanted_milk", Items.MILK_BUCKET, PetStat.ENCHANTED_MILK,
			"sanctuary", Items.GOLDEN_CARROT, PetStat.SANCTUARY,
			"herd_bond", Items.LEAD, PetStat.HERD_BOND).build();

	/** Explorer. */
	public static final SkillTree CHICKEN = new Builder("chicken").sustenance(
			"golden_egg", Items.GOLD_INGOT, PetStat.GOLDEN_EGG,
			"sky_ride", Items.FEATHER, PetStat.SKY_RIDE,
			"phoenix", Items.BLAZE_POWDER, PetStat.PHOENIX).build();

	/** Protector. */
	public static final SkillTree SHEEP = new Builder("sheep").sustenance(
			"endless_wool", Items.SHEARS, PetStat.ENDLESS_WOOL,
			"wool_mantle", Items.WOOL.white(), PetStat.WOOL_MANTLE,
			"wool_cloud", Items.STRING, PetStat.WOOL_CLOUD).build();

	/** Treasure hunter. */
	public static final SkillTree PIG = new Builder("pig").sustenance(
			"truffle", Items.EMERALD, PetStat.TRUFFLE,
			"full_belly", Items.COOKED_PORKCHOP, PetStat.FULL_BELLY,
			"steed", Items.SADDLE, PetStat.STEED).build();

	/** Helper. */
	public static final SkillTree RABBIT = new Builder("rabbit").sustenance(
			"burrow", Items.CHEST, PetStat.BURROW,
			"lucky_foot", Items.RABBIT_FOOT, PetStat.LUCKY_FOOT,
			"blink", Items.ENDER_PEARL, PetStat.BLINK).build();

	/** Leader. */
	public static final SkillTree GOAT = new Builder("goat").sustenance(
			"shepherd", Items.WHEAT, PetStat.SHEPHERD,
			"war_horn", Items.GOAT_HORN, PetStat.WAR_HORN,
			"mountain_feet", Items.STONE, PetStat.MOUNTAIN_FEET).build();

	/** Archaeologist. */
	public static final SkillTree SNIFFER = new Builder("sniffer").sustenance(
			"ancient_dig", Items.BRUSH, PetStat.ANCIENT_DIG,
			"dig_buddy", Items.IRON_PICKAXE, PetStat.DIG_BUDDY,
			"ancient_bulk", Items.MOSS_BLOCK, PetStat.ANCIENT_BULK).build();

	/** Guardian against creepers. */
	public static final SkillTree CAT = new Builder("cat").sustenance(
			"hunter_gift", Items.RABBIT_HIDE, PetStat.HUNTER_GIFT,
			"creeper_ward", Items.CREEPER_HEAD, PetStat.CREEPER_WARD,
			"nine_lives", Items.STRING, PetStat.NINE_LIVES).build();

	/** Water healer. */
	public static final SkillTree AXOLOTL = new Builder("axolotl").sustenance(
			"pearl_diver", Items.NAUTILUS_SHELL, PetStat.PEARL_DIVER,
			"tidal_blessing", Items.HEART_OF_THE_SEA, PetStat.TIDAL_BLESSING,
			"hydrated", Items.WATER_BUCKET, PetStat.HYDRATED).build();

	/** Armourer. */
	public static final SkillTree ARMADILLO = new Builder("armadillo").sustenance(
			"armor_smith", Items.ANVIL, PetStat.ARMOR_SMITH,
			"shell_guard", Items.ARMADILLO_SCUTE, PetStat.SHELL_GUARD,
			"spiked_shell", Items.CACTUS, PetStat.SPIKED_SHELL).build();

	/** Cook. */
	public static final SkillTree MOOSHROOM = new Builder("mooshroom").sustenance(
			"suspicious_stew", Items.SUSPICIOUS_STEW, PetStat.SUSPICIOUS_STEW,
			"mushroom_feast", Items.MUSHROOM_STEW, PetStat.MUSHROOM_FEAST,
			"spore_cloud", Items.RED_MUSHROOM, PetStat.SPORE_CLOUD).build();

	/** Lookout. */
	public static final SkillTree PARROT = new Builder("parrot").sustenance(
			"pirate_loot", Items.GOLD_INGOT, PetStat.PIRATE_LOOT,
			"lookout", Items.SPYGLASS, PetStat.LOOKOUT,
			"evasive_flight", Items.FEATHER, PetStat.EVASIVE_FLIGHT).build();

	private SkillTrees() {
	}

	public static SkillTree forType(EntityType<?> type) {
		if (type == EntityTypes.COW) {
			return COW;
		}
		if (type == EntityTypes.CHICKEN) {
			return CHICKEN;
		}
		if (type == EntityTypes.SHEEP) {
			return SHEEP;
		}
		if (type == EntityTypes.PIG) {
			return PIG;
		}
		if (type == EntityTypes.RABBIT) {
			return RABBIT;
		}
		if (type == EntityTypes.GOAT) {
			return GOAT;
		}
		if (type == EntityTypes.SNIFFER) {
			return SNIFFER;
		}
		if (type == EntityTypes.CAT) {
			return CAT;
		}
		if (type == EntityTypes.AXOLOTL) {
			return AXOLOTL;
		}
		if (type == EntityTypes.ARMADILLO) {
			return ARMADILLO;
		}
		if (type == EntityTypes.MOOSHROOM) {
			return MOOSHROOM;
		}
		if (type == EntityTypes.PARROT) {
			return PARROT;
		}
		if (type == EntityTypes.SKELETON) {
			return SKELETON;
		}
		if (type == EntityTypes.CREEPER) {
			return CREEPER;
		}
		if (type == EntityTypes.WOLF) {
			return WOLF;
		}
		if (type == EntityTypes.ZOMBIE) {
			return ZOMBIE;
		}
		if (type == EntityTypes.SPIDER) {
			return SPIDER;
		}
		if (type == EntityTypes.BLAZE) {
			return BLAZE;
		}
		if (type == EntityTypes.BREEZE) {
			return BREEZE;
		}
		if (type == EntityTypes.WITCH) {
			return WITCH;
		}
		if (type == EntityTypes.BEE) {
			return BEE;
		}
		if (type == EntityTypes.FOX) {
			return FOX;
		}
		if (type == EntityTypes.ALLAY) {
			return ALLAY;
		}
		if (type == EntityTypes.POLAR_BEAR) {
			return POLAR_BEAR;
		}
		if (type == EntityTypes.ENDERMAN) {
			return ENDERMAN;
		}
		if (type == EntityTypes.SLIME) {
			return SLIME;
		}
		if (type == EntityTypes.EVOKER) {
			return EVOKER;
		}
		if (type == EntityTypes.IRON_GOLEM) {
			return IRON_GOLEM;
		}
		if (type == EntityTypes.SNOW_GOLEM) {
			return SNOW_GOLEM;
		}
		if (type == EntityTypes.CAVE_SPIDER) {
			return CAVE_SPIDER;
		}
		if (type == EntityTypes.WITHER_SKELETON) {
			return WITHER_SKELETON;
		}
		if (type == EntityTypes.HORSE) {
			return HORSE;
		}
		if (type == EntityTypes.DONKEY || type == EntityTypes.MULE) {
			return DONKEY;
		}
		if (type == EntityTypes.LLAMA) {
			return LLAMA;
		}
		if (type == EntityTypes.CAMEL) {
			return CAMEL;
		}
		if (type == EntityTypes.HAPPY_GHAST) {
			return HAPPY_GHAST;
		}
		return FIGHTER;
	}

	private static final class Builder {
		private final String id;
		private final List<SkillNode> nodes = new ArrayList<>();
		private com.cmsj.pet.PetCategory category = com.cmsj.pet.PetCategory.COMBAT;

		Builder(String id) {
			this.id = id;
		}

		Builder node(String nodeId, SkillBranch branch, int tier, int maxRank, Item icon, PetStat stat, float perRank) {
			nodes.add(new SkillNode(nodeId, KEY + nodeId, branch, tier, maxRank, icon, List.of(new Effect(stat, perRank))));
			return this;
		}

		/**
		 * The common nodes of a passive pet's tree (Production, Support, Vitality) around its three uniques.
		 */
		Builder sustenance(String production, Item productionIcon, PetStat productionStat,
						   String support, Item supportIcon, PetStat supportStat,
						   String vitality, Item vitalityIcon, PetStat vitalityStat) {
			category = com.cmsj.pet.PetCategory.SUSTENANCE;
			return node("yield", DAMAGE, 0, 5, Items.BUNDLE, PetStat.YIELD, 0.1F)
					.node("rhythm", DAMAGE, 0, 3, Items.CLOCK, PetStat.PRODUCE_RATE, 0.08F)
					.node("quality", DAMAGE, 1, 3, Items.GOLD_NUGGET, PetStat.QUALITY, 0.03F)
					.node("barn", DAMAGE, 1, 1, Items.BARREL, PetStat.BARN, 1.0F)
					.node("abundance", DAMAGE, 2, 2, Items.HAY_BLOCK, PetStat.YIELD, 0.1F)
					.node(production, DAMAGE, 3, 1, productionIcon, productionStat, 1.0F)
					.node("aura_reach", UTILITY, 0, 3, Items.BEACON, PetStat.AURA_RANGE, 2.0F)
					.node("lasting", UTILITY, 0, 3, Items.HONEY_BOTTLE, PetStat.BUFF_DURATION, 0.2F)
					.node("inspire", UTILITY, 1, 3, Items.EXPERIENCE_BOTTLE, PetStat.INSPIRE, 0.1F)
					.node("agility", UTILITY, 1, 3, Items.SUGAR, PetStat.SPEED, 0.06F)
					.node("regeneration", UTILITY, 2, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
					.node(support, UTILITY, 3, 1, supportIcon, supportStat, 1.0F)
					.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
					.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
					.node("flee", RESISTANCE, 1, 3, Items.FEATHER, PetStat.FLEE, 1.0F)
					.node("thick_hide", RESISTANCE, 1, 3, Items.LEATHER, PetStat.DAMAGE_GUARD, 0.05F)
					.node("alarm", RESISTANCE, 2, 1, Items.BELL, PetStat.ALARM, 1.0F)
					.node("dodge", RESISTANCE, 2, 3, Items.RABBIT_FOOT, PetStat.DODGE, 0.06F)
					.node(vitality, RESISTANCE, 3, 1, vitalityIcon, vitalityStat, 1.0F);
		}

		/**
		 * The common nodes of a mount's tree (Travel, Cargo, Resistance) around its three uniques. The first two
		 * Travel nodes are how the mount moves: speed and jump on the ground, flying speed in the air.
		 */
		Builder mount(String moveA, Item moveAIcon, PetStat moveAStat, float moveAPerRank,
					  String moveB, Item moveBIcon, PetStat moveBStat, float moveBPerRank,
					  String travel, Item travelIcon, PetStat travelStat,
					  String cargo, Item cargoIcon, PetStat cargoStat,
					  String resistance, Item resistanceIcon, PetStat resistanceStat) {
			category = com.cmsj.pet.PetCategory.MOUNT;
			return node(moveA, DAMAGE, 0, 5, moveAIcon, moveAStat, moveAPerRank)
					.node(moveB, DAMAGE, 0, 3, moveBIcon, moveBStat, moveBPerRank)
					.node("swimmer", DAMAGE, 1, 3, Items.PRISMARINE_SHARD, PetStat.WATER_SPEED, 0.33F)
					.node("surefoot", DAMAGE, 1, 2, Items.FEATHER, PetStat.FALL_GUARD, 0.5F)
					.node("spur", DAMAGE, 2, 2, Items.BLAZE_POWDER, PetStat.SPUR, 2.0F)
					.node("tireless", DAMAGE, 2, 2, Items.HAY_BLOCK, PetStat.TIRELESS, 0.5F)
					.node(travel, DAMAGE, 3, 1, travelIcon, travelStat, 1.0F)
					.node("saddlebags", UTILITY, 0, 3, Items.BUNDLE, PetStat.SADDLEBAGS, 1.0F)
					.node("steady_ride", UTILITY, 0, 3, Items.SADDLE, PetStat.RIDER_SHIELD, 0.06F)
					.node("collector", UTILITY, 1, 3, Items.HOPPER, PetStat.COLLECT, 3.0F)
					.node("regeneration", UTILITY, 1, 3, Items.GLISTERING_MELON_SLICE, PetStat.REGEN, 1.0F)
					.node("night_eyes", UTILITY, 2, 1, Items.ENDER_EYE, PetStat.NIGHT_EYES, 1.0F)
					.node(cargo, UTILITY, 3, 1, cargoIcon, cargoStat, 1.0F)
					.node("vigor", RESISTANCE, 0, 5, Items.GOLDEN_APPLE, PetStat.MAX_HEALTH, 2.0F)
					.node("armor", RESISTANCE, 0, 4, Items.IRON_CHESTPLATE, PetStat.ARMOR, 1.0F)
					.node("dodge", RESISTANCE, 1, 3, Items.RABBIT_FOOT, PetStat.DODGE, 0.06F)
					.node("steadfast", RESISTANCE, 1, 3, Items.ANVIL, PetStat.KNOCKBACK_RESISTANCE, 0.1F)
					.node("thick_hide", RESISTANCE, 2, 3, Items.LEATHER, PetStat.DAMAGE_GUARD, 0.05F)
					.node("fireproof", RESISTANCE, 2, 2, Items.MAGMA_CREAM, PetStat.FIRE_GUARD, 0.2F)
					.node(resistance, RESISTANCE, 3, 1, resistanceIcon, resistanceStat, 1.0F);
		}

		SkillTree build() {
			return new SkillTree(id, List.copyOf(nodes), category);
		}
	}
}
