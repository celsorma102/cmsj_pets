package com.cmsj.pet.kind.combat;

import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.fightTarget;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.isEnemyOf;
import static com.cmsj.pet.PetHelpers.melee;

/** Husk: famished sands, dust storm and mummified. */
public final class HuskKind implements PetKind {
	public static final float HUNGRY_BONUS = 0.3F;
	public static final int HUNGER_TICKS = 140;
	public static final int DUST_STORM_COOLDOWN = 400;
	public static final int DUST_STORM_TICKS = 60;
	public static final double DUST_STORM_RADIUS = 4.0;
	public static final float MUMMIFIED_FIRE_GUARD = 0.4F;

	@Override
	public SkillTree tree() {
		return SkillTrees.get("husk");
	}

	/** Dust storm: while fighting, blinds the enemies around now and then. */
	@Override
	public void tick(ServerLevel level, Mob husk) {
		if (fightTarget(husk) == null || !PetCooldowns.use(husk, PetStat.DUST_STORM, DUST_STORM_COOLDOWN)) {
			return;
		}
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, husk.getBoundingBox().inflate(DUST_STORM_RADIUS),
				entity -> isEnemyOf(husk, entity))) {
			effect(near, MobEffects.BLINDNESS, DUST_STORM_TICKS, 0);
		}
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), husk.getX(), husk.getY(0.5),
				husk.getZ(), 80, DUST_STORM_RADIUS / 2.0, 0.6, DUST_STORM_RADIUS / 2.0, 0.1);
		level.playSound(null, husk.blockPosition(), SoundEvents.SAND.breakSound().orElseThrow(), SoundSource.NEUTRAL, 1.0F, 0.6F);
	}

	/** Famished sands: hungry targets take more damage. */
	@Override
	public float modifyDamageDealt(ServerLevel level, Mob husk, LivingEntity victim, DamageSource source, float damage) {
		return has(husk, PetStat.FAMISHED_SANDS) && victim.hasEffect(MobEffects.HUNGER) ? damage * (1.0F + HUNGRY_BONUS) : damage;
	}

	/** Famished sands: hits give Hunger II. */
	@Override
	public void afterHit(ServerLevel level, Mob husk, LivingEntity victim, DamageSource source, float damage) {
		if (melee(source) && has(husk, PetStat.FAMISHED_SANDS) && victim.isAlive()) {
			effect(victim, MobEffects.HUNGER, HUNGER_TICKS, 1);
		}
	}

	/** Mummified: fire hurts less (its hunger drains at half speed, see PetHunger). */
	@Override
	public float modifyDamageTaken(ServerLevel level, Mob husk, DamageSource source, float damage) {
		return has(husk, PetStat.MUMMIFIED) && source.is(DamageTypeTags.IS_FIRE) ? damage * (1.0F - MUMMIFIED_FIRE_GUARD) : damage;
	}
}
