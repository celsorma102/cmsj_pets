package com.cmsj.pet.kind.combat;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.phys.Vec3;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.fightTarget;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.isEnemyOf;
import static com.cmsj.pet.PetHelpers.toggleModifier;

/** Drowned: storm trident, undertow and drowned breath. */
public final class DrownedKind implements PetKind {
	public static final float TRIDENT_BONUS = 2.0F;
	public static final float LIGHTNING_DAMAGE = 5.0F;
	public static final int UNDERTOW_COOLDOWN = 100;
	public static final double UNDERTOW_RANGE = 10.0;
	public static final double UNDERTOW_PULL = 0.8;
	public static final int UNDERTOW_SLOW_TICKS = 60;
	public static final int BREATH_HEAL_EVERY = 40;
	public static final double BREATH_SWIM_BONUS = 0.3;
	private static final Identifier BREATH_ID = Cmsj_pets.id("drowned_breath");

	@Override
	public SkillTree tree() {
		return SkillTrees.get("drowned");
	}

	@Override
	public void tick(ServerLevel level, Mob drowned) {
		boolean breath = drowned.isInWater() && has(drowned, PetStat.DROWNED_BREATH);
		// Drowned breath: swims faster and heals while in water.
		toggleModifier(drowned, Attributes.MOVEMENT_SPEED, BREATH_ID, BREATH_SWIM_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, breath);
		if (breath && drowned.tickCount % BREATH_HEAL_EVERY == 0 && drowned.getHealth() < drowned.getMaxHealth()) {
			drowned.heal(1.0F);
			level.sendParticles(ParticleTypes.BUBBLE, drowned.getX(), drowned.getY(0.6), drowned.getZ(), 6, 0.3, 0.3, 0.3, 0.05);
		}
		if (drowned.isInWater() && fightTarget(drowned) != null) {
			undertow(level, drowned);
		}
	}

	/** Undertow: enemies in the water around are pulled to the drowned and slowed. */
	private static void undertow(ServerLevel level, Mob drowned) {
		var pulled = level.getEntitiesOfClass(LivingEntity.class, drowned.getBoundingBox().inflate(UNDERTOW_RANGE),
				entity -> entity.isInWater() && isEnemyOf(drowned, entity) && entity.distanceToSqr(drowned) > 4.0);
		if (pulled.isEmpty() || !PetCooldowns.use(drowned, PetStat.UNDERTOW, UNDERTOW_COOLDOWN)) {
			return;
		}
		for (LivingEntity enemy : pulled) {
			Vec3 pull = drowned.position().subtract(enemy.position()).normalize().scale(UNDERTOW_PULL);
			enemy.push(pull.x, pull.y, pull.z);
			effect(enemy, MobEffects.SLOWNESS, UNDERTOW_SLOW_TICKS, 1);
			level.sendParticles(ParticleTypes.BUBBLE, enemy.getX(), enemy.getY(0.5), enemy.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
		}
		level.playSound(null, drowned.blockPosition(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, SoundSource.NEUTRAL, 1.0F, 1.0F);
	}

	/** Storm trident: a thrown trident hits harder. */
	@Override
	public float modifyDamageDealt(ServerLevel level, Mob drowned, LivingEntity victim, DamageSource source, float damage) {
		return source.getDirectEntity() instanceof ThrownTrident && has(drowned, PetStat.STORM_TRIDENT) ? damage + TRIDENT_BONUS : damage;
	}

	/** Storm trident: in a thunderstorm, a thrown trident calls lightning (that sets nothing on fire) on what it hit. */
	@Override
	public void afterHit(ServerLevel level, Mob drowned, LivingEntity victim, DamageSource source, float damage) {
		if (!(source.getDirectEntity() instanceof ThrownTrident) || !has(drowned, PetStat.STORM_TRIDENT) || !level.isThundering()
				|| !level.canSeeSky(victim.blockPosition())) {
			return;
		}
		LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
		if (bolt != null) {
			bolt.snapTo(victim.getX(), victim.getY(), victim.getZ());
			bolt.setVisualOnly(true);
			level.addFreshEntity(bolt);
		}
		victim.hurtServer(level, level.damageSources().lightningBolt(), LIGHTNING_DAMAGE);
	}
}
