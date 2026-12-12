package com.cmsj.pet.kind.combat;

import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.melee;

/** Breeze: cyclone, updraft and gust guard. Its attack target follows the pet's target (sensor mixin). */
public final class BreezeKind implements PetKind {
	public static final float CYCLONE_DAMAGE = 3.0F;
	public static final double UPDRAFT_RANGE = 16.0;
	public static final int GUST_COOLDOWN = 60;

	@Override
	public SkillTree tree() {
		return SkillTrees.get("breeze");
	}

	/** Cyclone: its wind charges hit harder… */
	@Override
	public float modifyDamageDealt(ServerLevel level, Mob breeze, LivingEntity victim, DamageSource source, float damage) {
		return has(breeze, PetStat.CYCLONE) && source.is(DamageTypeTags.IS_PROJECTILE) ? damage + CYCLONE_DAMAGE : damage;
	}

	/** …and lift the victim. */
	@Override
	public void afterHit(ServerLevel level, Mob breeze, LivingEntity victim, DamageSource source, float damage) {
		if (source.is(DamageTypeTags.IS_PROJECTILE) && victim.isAlive() && has(breeze, PetStat.CYCLONE)) {
			effect(victim, MobEffects.LEVITATION, 20, 3);
			level.sendParticles(ParticleTypes.GUST, victim.getX(), victim.getY(0.5), victim.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	/** Updraft: no fall damage for the owner nearby. */
	@Override
	public boolean allowOwnerDamage(ServerLevel level, Mob breeze, ServerPlayer owner, DamageSource source, float amount) {
		if (!source.is(DamageTypeTags.IS_FALL) || !has(breeze, PetStat.UPDRAFT) || breeze.distanceToSqr(owner) > UPDRAFT_RANGE * UPDRAFT_RANGE) {
			return true;
		}
		level.sendParticles(ParticleTypes.GUST, owner.getX(), owner.getY(), owner.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
		return false;
	}

	/** Gust guard: whoever hits the breeze up close is blown away. */
	@Override
	public void afterHurt(ServerLevel level, Mob breeze, DamageSource source, float damage) {
		if (!melee(source) || !(source.getEntity() instanceof LivingEntity hitter) || hitter == breeze || Pets.sameTeam(breeze, hitter)
				|| !PetCooldowns.use(breeze, PetStat.GUST_GUARD, GUST_COOLDOWN)) {
			return;
		}
		hitter.knockback(1.5, breeze.getX() - hitter.getX(), breeze.getZ() - hitter.getZ(), source, 0.0F);
		level.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, breeze.getX(), breeze.getY(0.5), breeze.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
		level.playSound(null, breeze.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.NEUTRAL, 1.0F, 1.0F);
	}
}
