package com.cmsj.pet.skill;

import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntityType;
import com.cmsj.pet.PetHelpers;
import com.cmsj.mixin.CreeperAccessor;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKindEvents;
import com.cmsj.pet.kind.PetMounts;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.anyPet;

/** What the learned skills do in combat and over time. Stat values come from {@link PetSkills#stat}. */
public final class PetAbilities {
	private static final float CRIT_MULTIPLIER = 1.5F;
	private static final int MARK_TICKS = 120;
	/** Undying and Last spark: once every 5 minutes. */
	private static final int SAVE_COOLDOWN = 6000;
	private static final int REGEN_INTERVAL = 100;
	private static final int SENTINEL_INTERVAL = 100;
	private static final int WAR_CRY_INTERVAL = 200;
	private static final float MAX_GUARD = 0.8F;
	/** Thick fur, thick hide…: at most half the damage. */
	private static final float MAX_DAMAGE_GUARD = 0.5F;

	/** Marked target -> who marked it and how much extra damage the owner's side deals to it. */
	private static final Map<UUID, Mark> MARKS = new HashMap<>();

	private record Mark(UUID owner, long until, float bonus) {
	}

	private PetAbilities() {
	}

	public static void init() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(PetAbilities::allowDamage);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> afterDamage(entity, source, damageTaken));
		ServerLivingEntityEvents.ALLOW_DEATH.register(PetAbilities::allowDeath);
		ServerLivingEntityEvents.AFTER_DEATH.register(PetAbilities::afterDeath);
	}


	private static boolean isMelee(DamageSource source) {
		return source.getEntity() != null && source.getDirectEntity() == source.getEntity()
				&& !source.is(DamageTypeTags.IS_PROJECTILE) && !source.is(DamageTypeTags.IS_EXPLOSION) && !source.is(DamageTypeTags.IS_FIRE)
				&& !source.is(DamageTypes.THORNS);
	}

	// ---------------------------------------------------------------- damage

	/**
	 * Changes damage before it is applied (called from the LivingEntity mixin): the half base of pet arrows and
	 * explosions, damage skills of the attacker, marks, and resistances of the victim.
	 */
	public static float modifyDamage(LivingEntity victim, ServerLevel level, DamageSource source, float damage) {
		if (damage <= 0.0F) {
			return damage;
		}
		Entity attackerEntity = source.getEntity();
		Mob attacker = anyPet(attackerEntity);
		if (attacker != null && !Pets.sameTeam(attacker, victim)) {
			boolean projectile = source.is(DamageTypeTags.IS_PROJECTILE);
			boolean explosion = source.is(DamageTypeTags.IS_EXPLOSION);
			boolean bullet = PetHelpers.bullet(source);
			if (projectile || bullet || explosion || source.getDirectEntity() instanceof EvokerFangs) {
				// Melee is halved through the attack damage attribute; arrows, blasts and evoker fangs are halved here.
				damage *= (float) PetSkills.share(attacker);
			}
			if (projectile) {
				damage += PetSkills.stat(attacker, PetStat.ARROW_DAMAGE);
			}
			if (bullet) {
				// The weapon skills as a percentage: a flat bonus per bullet would be far too much on an automatic gun.
				damage *= 1.0F + PetSkills.stat(attacker, PetStat.ARROW_DAMAGE) / 15.0F + PetSkills.stat(attacker, PetStat.ATTACK_DAMAGE) / 30.0F;
			}
			if (explosion) {
				damage *= 1.0F + PetSkills.stat(attacker, PetStat.EXPLOSION_DAMAGE);
			}
			if (attacker.getRandom().nextFloat() < PetSkills.stat(attacker, PetStat.CRIT_CHANCE)) {
				damage *= CRIT_MULTIPLIER;
				level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.6), victim.getZ(), 12, 0.3, 0.4, 0.3, 0.2);
			}
			if (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC)) {
				damage *= 1.0F + PetSkills.stat(attacker, PetStat.MAGIC_DAMAGE);
			}
			if (attacker.getHealth() < attacker.getMaxHealth() * 0.5F) {
				damage *= 1.0F + PetSkills.stat(attacker, PetStat.FURY);
			}
			if (victim.getHealth() < victim.getMaxHealth() * 0.3F) {
				damage *= 1.0F + PetSkills.stat(attacker, PetStat.EXECUTE);
			}
		}

		Mark mark = MARKS.get(victim.getUUID());
		if (mark != null && attackerEntity != null) {
			if (level.getGameTime() > mark.until()) {
				MARKS.remove(victim.getUUID());
			} else if (mark.owner().equals(Pets.teamOf(attackerEntity))) {
				damage *= 1.0F + mark.bonus();
			}
		}

		Mob defender = anyPet(victim);
		if (defender != null) {
			float guard = 0.0F;
			if (source.is(DamageTypeTags.IS_PROJECTILE)) {
				guard += PetSkills.stat(defender, PetStat.PROJECTILE_GUARD);
			}
			if (source.is(DamageTypeTags.IS_FIRE)) {
				guard += PetSkills.stat(defender, PetStat.FIRE_GUARD);
			}
			if (source.is(DamageTypeTags.IS_EXPLOSION)) {
				guard += PetSkills.stat(defender, PetStat.BLAST_GUARD);
			}
			damage *= 1.0F - Math.min(MAX_GUARD, guard);
			damage *= 1.0F - Math.min(MAX_DAMAGE_GUARD, PetSkills.stat(defender, PetStat.DAMAGE_GUARD));
		}
		damage = PetMounts.modifyDamage(victim, level, source, damage);
		return PetKindEvents.modifyDamage(victim, level, source, damage);
	}

	/** Dodge: a pet may avoid an attack completely. */
	private static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
		Mob defender = anyPet(victim);
		Entity attacker = source.getEntity();
		if (defender == null || attacker == null || Pets.sameTeam(defender, attacker)) {
			return true;
		}
		if (defender.getRandom().nextFloat() < PetSkills.stat(defender, PetStat.DODGE)) {
			if (defender.level() instanceof ServerLevel level) {
				level.sendParticles(ParticleTypes.CLOUD, defender.getX(), defender.getY(0.5), defender.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
				level.playSound(null, defender.blockPosition(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.NEUTRAL, 1.0F, 1.4F);
			}
			return false;
		}
		return true;
	}

	/** On-hit effects, lifesteal and thorns, once the damage really happened. */
	private static void afterDamage(LivingEntity victim, DamageSource source, float damageTaken) {
		if (!(victim.level() instanceof ServerLevel level) || damageTaken <= 0.0F) {
			return;
		}
		Mob attacker = anyPet(source.getEntity());
		if (attacker != null && !Pets.sameTeam(attacker, victim) && victim.isAlive()) {
			onHit(level, attacker, victim, source, damageTaken);
		}

		Mob defender = anyPet(victim);
		if (defender != null && isMelee(source) && source.getEntity() instanceof LivingEntity hitter && !Pets.sameTeam(defender, hitter)) {
			float thorns = PetSkills.stat(defender, PetStat.THORNS);
			if (thorns > 0.0F) {
				hitter.hurtServer(level, level.damageSources().thorns(defender), damageTaken * thorns);
			}
		}
	}

	/** Shieldbearer: part of the damage a pet blocks with its shield goes back to whoever dealt it. */
	public static void shieldCounter(LivingEntity defender, ServerLevel level, DamageSource source, float blocked) {
		Mob pet = anyPet(defender);
		if (pet == null || blocked <= 0.0F || !(source.getEntity() instanceof LivingEntity attacker) || Pets.sameTeam(pet, attacker)) {
			return;
		}
		float counter = PetSkills.stat(pet, PetStat.SHIELD_COUNTER);
		if (counter > 0.0F) {
			attacker.hurtServer(level, level.damageSources().thorns(pet), blocked * counter);
		}
	}

	/** What a skeleton's own arrows or sword would add, carried by its bullets; and Taut string's push. */
	private static void bulletEffects(LivingEntity victim, Mob pet, DamageSource source, float damage) {
		EntityType<?> type = pet.getType();
		if (type == EntityTypes.STRAY) {
			effect(victim, MobEffects.SLOWNESS, 5.0F, 0, pet);
		} else if (type == EntityTypes.BOGGED) {
			effect(victim, MobEffects.POISON, 5.0F, 0, pet);
		} else if (type == EntityTypes.PARCHED) {
			effect(victim, MobEffects.WEAKNESS, 5.0F, 0, pet);
		} else if (type == EntityTypes.WITHER_SKELETON) {
			effect(victim, MobEffects.WITHER, 10.0F, 0, pet);
		}
		float knockback = PetSkills.stat(pet, PetStat.BOW_KNOCKBACK);
		if (knockback > 0.0F) {
			victim.knockback(knockback * 0.15, pet.getX() - victim.getX(), pet.getZ() - victim.getZ(), source, damage);
		}
	}

	private static void onHit(ServerLevel level, Mob pet, LivingEntity victim, DamageSource source, float damage) {
		if (PetHelpers.bullet(source)) {
			bulletEffects(victim, pet, source, damage);
		}
		int burn = Math.round(PetSkills.stat(pet, PetStat.BURN) * 20.0F);
		if (burn > 0) {
			victim.igniteForTicks(burn);
		}
		effect(victim, MobEffects.SLOWNESS, PetSkills.stat(pet, PetStat.SLOW), 0, pet);
		effect(victim, MobEffects.WEAKNESS, PetSkills.stat(pet, PetStat.WEAKEN), 0, pet);
		effect(victim, MobEffects.POISON, PetSkills.stat(pet, PetStat.POISON), 0, pet);
		effect(victim, MobEffects.SLOWNESS, PetSkills.stat(pet, PetStat.STUN), 2, pet);

		float mark = PetSkills.stat(pet, PetStat.MARK);
		UUID owner = Pets.teamOf(pet);
		if (mark > 0.0F && owner != null) {
			MARKS.put(victim.getUUID(), new Mark(owner, level.getGameTime() + MARK_TICKS, mark));
			victim.addEffect(new MobEffectInstance(MobEffects.GLOWING, MARK_TICKS, 0, false, false), pet);
		}

		float shockwave = PetSkills.stat(pet, PetStat.SHOCKWAVE);
		if (shockwave > 0.0F && (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.IS_PROJECTILE))) {
			victim.knockback(shockwave, pet.getX() - victim.getX(), pet.getZ() - victim.getZ(), source, damage);
		}

		float lifesteal = PetSkills.stat(pet, PetStat.LIFESTEAL);
		if (lifesteal > 0.0F) {
			pet.heal(damage * lifesteal);
		}
	}

	private static void effect(LivingEntity victim, Holder<MobEffect> effect,
							   float seconds, int amplifier, Entity source) {
		if (seconds > 0.0F) {
			victim.addEffect(new MobEffectInstance(effect, Math.round(seconds * 20.0F), amplifier), source);
		}
	}

	// ---------------------------------------------------------------- death

	/** Undying and Last spark keep the pet alive once every 5 minutes. */
	private static boolean allowDeath(LivingEntity entity, DamageSource source, float amount) {
		Mob pet = anyPet(entity);
		if (pet == null || !(pet.level() instanceof ServerLevel level) || PetDowned.isDowned(pet)) {
			return true;
		}
		long now = level.getGameTime();
		if (!PetCooldowns.ready(pet, PetCooldowns.SAVE)) {
			return true;
		}
		if (pet instanceof Creeper creeper && PetSkills.stat(pet, PetStat.LAST_SPARK) > 0.0F) {
			PetCooldowns.start(pet, PetCooldowns.SAVE, SAVE_COOLDOWN);
			pet.setHealth(1.0F);
			((CreeperAccessor) creeper).cmsj$explode();
			return false;
		}
		if (PetSkills.stat(pet, PetStat.UNDYING) > 0.0F) {
			PetCooldowns.start(pet, PetCooldowns.SAVE, SAVE_COOLDOWN);
			pet.setHealth(Math.max(1.0F, pet.getMaxHealth() * 0.2F));
			pet.removeAllEffects();
			pet.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 1));
			pet.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
			level.broadcastEntityEvent(pet, (byte) 35);
			return false;
		}
		return true;
	}

	/** Scavenger: enemies killed by the pet may drop arrows. */
	private static void afterDeath(LivingEntity victim, DamageSource source) {
		MARKS.remove(victim.getUUID());
		Mob pet = anyPet(source.getEntity());
		if (pet != null && victim.level() instanceof ServerLevel level && !Pets.sameTeam(pet, victim)
				&& pet.getRandom().nextFloat() < PetSkills.stat(pet, PetStat.SCAVENGER)) {
			victim.spawnAtLocation(level, new ItemStack(Items.ARROW, 1 + pet.getRandom().nextInt(2)));
		}
	}

	// ---------------------------------------------------------------- over time

	/** Regeneration, Sentinel and War cry. Called every server tick for every pet. */
	public static void tick(Mob pet) {
		if (!(pet.level() instanceof ServerLevel level) || !pet.isAlive()) {
			return;
		}
		int time = pet.tickCount + pet.getId();
		if (time % REGEN_INTERVAL == 0) {
			float regen = PetSkills.stat(pet, PetStat.REGEN);
			if (regen > 0.0F && pet.getHealth() < pet.getMaxHealth()) {
				pet.heal(regen);
			}
		}
		if (time % SENTINEL_INTERVAL == 0 && PetSkills.stat(pet, PetStat.HUNTER_SENSE) > 0.0F) {
			for (Mob enemy : level.getEntitiesOfClass(Mob.class, pet.getBoundingBox().inflate(16.0),
					mob -> mob instanceof Enemy && !Pets.isPet(mob) && mob.isAlive())) {
				enemy.addEffect(new MobEffectInstance(MobEffects.GLOWING, SENTINEL_INTERVAL + 10, 0, false, false), pet);
			}
		}
		if (time % WAR_CRY_INTERVAL == 0 && PetSkills.stat(pet, PetStat.WAR_CRY) > 0.0F && Pets.mayFight(pet) && pet.getTarget() != null) {
			UUID team = Pets.teamOf(pet);
			for (LivingEntity ally : level.getEntitiesOfClass(LivingEntity.class, pet.getBoundingBox().inflate(8.0),
					living -> team != null && team.equals(Pets.teamOf(living)))) {
				ally.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 100, 0), pet);
			}
			level.playSound(null, pet.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 0.6F, 1.5F);
		}
	}

	// ---------------------------------------------------------------- creeper

	public static float blastRadius(Creeper creeper, float vanillaRadius) {
		float radius = vanillaRadius + PetSkills.stat(creeper, PetStat.BLAST_RADIUS);
		return creeper.isPowered() ? radius * 2.0F : radius;
	}

	public static int blastCooldown(Creeper creeper, int vanillaCooldown) {
		return Math.round(vanillaCooldown * (1.0F - Math.min(0.6F, PetSkills.stat(creeper, PetStat.RECHARGE))));
	}

	/** After a pet creeper's blast: Healing blast heals the owner and the owner's pets caught in it. */
	public static void afterBlast(Creeper creeper, ServerLevel level, float radius) {
		float heal = PetSkills.stat(creeper, PetStat.HEALING_BLAST);
		UUID team = Pets.teamOf(creeper);
		if (heal <= 0.0F || team == null) {
			return;
		}
		for (LivingEntity ally : level.getEntitiesOfClass(LivingEntity.class, creeper.getBoundingBox().inflate(radius),
				living -> team.equals(Pets.teamOf(living)) && living.isAlive())) {
			ally.heal(heal);
			level.sendParticles(ParticleTypes.HEART, ally.getX(), ally.getY(0.8), ally.getZ(), 3, 0.3, 0.3, 0.3, 0.0);
		}
	}
}
