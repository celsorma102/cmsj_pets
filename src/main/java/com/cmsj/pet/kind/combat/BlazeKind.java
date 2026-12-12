package com.cmsj.pet.kind.combat;

import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.isEnemyOf;
import static com.cmsj.pet.PetHelpers.melee;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Blaze: inferno, fire blessing and flame shield. Its fireballs don't set blocks on fire (mixin). */
public final class BlazeKind implements PetKind {
	public static final double INFERNO_RADIUS = 2.5;
	public static final float INFERNO_DAMAGE = 2.0F;
	public static final float FLAME_SHIELD_DAMAGE = 2.0F;
	public static final double FIRE_BLESSING_RANGE = 8.0;

	@Override
	public SkillTree tree() {
		return SkillTrees.get("blaze");
	}

	/** Fire blessing: the owner nearby resists fire. */
	@Override
	public void tick(ServerLevel level, Mob blaze) {
		if ((blaze.tickCount + blaze.getId()) % 40 == 0 && has(blaze, PetStat.FIRE_BLESSING)) {
			ServerPlayer owner = nearOwner(blaze, FIRE_BLESSING_RANGE);
			if (owner != null) {
				owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0, true, false));
			}
		}
	}

	/** Inferno: its fireballs set the enemies around the victim on fire. */
	@Override
	public void afterHit(ServerLevel level, Mob blaze, LivingEntity victim, DamageSource source, float damage) {
		if (!source.is(DamageTypeTags.IS_PROJECTILE) || !has(blaze, PetStat.INFERNO)) {
			return;
		}
		level.sendParticles(ParticleTypes.FLAME, victim.getX(), victim.getY(0.5), victim.getZ(), 30, 1.0, 0.5, 1.0, 0.05);
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(INFERNO_RADIUS),
				entity -> entity != victim && isEnemyOf(blaze, entity))) {
			near.igniteForSeconds(4.0F);
			near.hurtServer(level, level.damageSources().onFire(), INFERNO_DAMAGE);
		}
	}

	/** Flame shield: whoever hits the blaze up close burns. */
	@Override
	public void afterHurt(ServerLevel level, Mob blaze, DamageSource source, float damage) {
		if (has(blaze, PetStat.FLAME_SHIELD) && melee(source) && source.getEntity() instanceof LivingEntity hitter && hitter != blaze
				&& !Pets.sameTeam(blaze, hitter)) {
			hitter.igniteForSeconds(5.0F);
			hitter.hurtServer(level, level.damageSources().onFire(), FLAME_SHIELD_DAMAGE);
			level.sendParticles(ParticleTypes.FLAME, blaze.getX(), blaze.getY(0.5), blaze.getZ(), 20, 0.5, 0.5, 0.5, 0.05);
		}
	}
}
