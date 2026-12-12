package com.cmsj.pet.kind.combat;

import com.cmsj.pet.kind.PetBrains;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.List;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.fightTarget;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.isEnemyOf;

/** Zoglin: blind fury, terror and ravenous undead. */
public final class ZoglinKind implements PetKind {
	public static final double FURY_RANGE = 6.0;
	public static final float FURY_PER_ENEMY = 0.08F;
	public static final float FURY_MAX = 0.4F;
	public static final double TERROR_RANGE = 6.0;
	public static final float KILL_HEAL = 4.0F;

	@Override
	public SkillTree tree() {
		return SkillTrees.get("zoglin");
	}

	@Override
	public void tick(ServerLevel level, Mob zoglin) {
		PetBrains.sync(zoglin);
		// Terror: fighting, it slows the enemies around.
		if (zoglin.tickCount % 20 == 0 && fightTarget(zoglin) != null && has(zoglin, PetStat.TERROR)) {
			for (LivingEntity enemy : enemies(level, zoglin, TERROR_RANGE)) {
				effect(enemy, MobEffects.SLOWNESS, 30, 0);
			}
		}
	}

	private static List<LivingEntity> enemies(ServerLevel level, Mob zoglin, double range) {
		return level.getEntitiesOfClass(LivingEntity.class, zoglin.getBoundingBox().inflate(range), entity -> isEnemyOf(zoglin, entity));
	}

	/** Blind fury: stronger for each enemy around. */
	@Override
	public float modifyDamageDealt(ServerLevel level, Mob zoglin, LivingEntity victim, DamageSource source, float damage) {
		if (!has(zoglin, PetStat.BLIND_FURY)) {
			return damage;
		}
		return damage * (1.0F + Math.min(FURY_MAX, FURY_PER_ENEMY * enemies(level, zoglin, FURY_RANGE).size()));
	}

	/** Ravenous undead: kills heal it (like every undead, it already shrugs off Poison). */
	@Override
	public void afterKill(ServerLevel level, Mob zoglin, LivingEntity victim, DamageSource source) {
		if (has(zoglin, PetStat.RAVENOUS_UNDEAD)) {
			zoglin.heal(KILL_HEAL);
			level.sendParticles(ParticleTypes.HEART, zoglin.getX(), zoglin.getEyeY(), zoglin.getZ(), 4, 0.4, 0.3, 0.4, 0.0);
		}
	}
}
