package com.cmsj.pet.kind;

import com.cmsj.pet.skill.SkillTree;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/**
 * What one kind of vanilla mob does as a pet: its skill tree and the hooks of its unique abilities. One class per
 * kind, registered for its entity types in {@link PetKindRegistry}; {@link PetKindEvents} calls the hooks.
 * Generic skills shared by many trees (damage, crits, guards…) stay in {@link com.cmsj.pet.skill.PetAbilities}.
 * <p>
 * Every hook has a default that does nothing, so a kind only writes the ones it needs. Unless a hook says otherwise,
 * {@code pet} is standing (not downed) and on the server.
 */
public interface PetKind {
	SkillTree tree();

	/** Once, when the mod starts: world-wide events the kind needs (entity loads, end of tick…). */
	default void init() {
	}

	/** When a mob becomes this pet or is loaded as one, after its owner goals were set: vanilla goals to drop, trust… */
	default void prepare(Mob pet) {
	}

	/** Every server tick. */
	default void tick(ServerLevel level, Mob pet) {
	}

	/** Damage the pet deals, before it is applied. */
	default float modifyDamageDealt(ServerLevel level, Mob pet, LivingEntity victim, DamageSource source, float damage) {
		return damage;
	}

	/** Damage the pet takes, before it is applied. */
	default float modifyDamageTaken(ServerLevel level, Mob pet, DamageSource source, float damage) {
		return damage;
	}

	/** Damage the mount the pet rides takes, before it is applied. */
	default float modifyMountDamage(ServerLevel level, Mob pet, LivingEntity mount, DamageSource source, float damage) {
		return damage;
	}

	/** Damage the pet's owner (nearby) takes, before it is applied. */
	default float modifyOwnerDamage(ServerLevel level, Mob pet, ServerPlayer owner, DamageSource source, float damage) {
		return damage;
	}

	/** False cancels damage to the pet (a dodge, an immunity). */
	default boolean allowDamage(ServerLevel level, Mob pet, DamageSource source, float amount) {
		return true;
	}

	/** False cancels damage to the pet's owner (nearby). */
	default boolean allowOwnerDamage(ServerLevel level, Mob pet, ServerPlayer owner, DamageSource source, float amount) {
		return true;
	}

	/** The pet hurt {@code victim} (not on its side). */
	default void afterHit(ServerLevel level, Mob pet, LivingEntity victim, DamageSource source, float damage) {
	}

	/** The pet was hurt. */
	default void afterHurt(ServerLevel level, Mob pet, DamageSource source, float damage) {
	}

	/** The pet's owner (nearby) was hurt. */
	default void afterOwnerHurt(ServerLevel level, Mob pet, ServerPlayer owner, DamageSource source, float damage) {
	}

	/** The pet is about to die: false keeps it alive. Runs before the pet goes down. */
	default boolean allowDeath(ServerLevel level, Mob pet, DamageSource source, float amount) {
		return true;
	}

	/** The pet's owner (nearby) is about to die: false keeps them alive. */
	default boolean allowOwnerDeath(ServerLevel level, Mob pet, ServerPlayer owner, DamageSource source, float amount) {
		return true;
	}

	/** The pet killed {@code victim}. */
	default void afterKill(ServerLevel level, Mob pet, LivingEntity victim, DamageSource source) {
	}

	/** The pet's victim drops its loot a second time when true. */
	default boolean doublesLoot(ServerLevel level, Mob pet, LivingEntity victim, DamageSource source) {
		return false;
	}

	/** True when the pet (standing or not) can't get this effect. */
	default boolean resists(Mob pet, MobEffectInstance effect) {
		return false;
	}

	/** The pet gave {@code target} (not on its side) an effect. */
	default void afterEffectGiven(ServerLevel level, Mob pet, LivingEntity target, MobEffectInstance effect) {
	}

	/** Every tick while the pet is down (so not standing): true when it got up on its own. */
	default boolean getUpAlone(ServerLevel level, Mob pet, int ticksLeft) {
		return false;
	}

	/**
	 * The owner used an item on the pet (before it is fed with it): true when the kind used it (a golden apple
	 * curing a zombie villager…).
	 */
	default boolean useItem(ServerPlayer owner, Mob pet, ItemStack stack) {
		return false;
	}

	/** The owner used an empty hand on the pet: true when the kind did something (opened a chest…). */
	default boolean interact(ServerPlayer owner, Mob pet) {
		return false;
	}
}
