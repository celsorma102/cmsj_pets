package com.cmsj.pet.kind.combat;

import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static com.cmsj.pet.PetHelpers.fightTarget;
import static com.cmsj.pet.PetHelpers.has;

/**
 * Snow golem: blizzard, deep freeze and cold heart. Vanilla snowballs only hurt blazes; a pet's snowballs hurt (see
 * the snowball mixin).
 */
public final class SnowGolemKind implements PetKind {
	/** Damage of a pet snow golem's snowball before the level-1 share (so 1 at the default share). */
	public static final float SNOWBALL_DAMAGE = 2.0F;
	public static final int BLIZZARD_COOLDOWN = 120;
	public static final int BLIZZARD_SNOWBALLS = 5;
	public static final double BLIZZARD_RANGE = 16.0;
	public static final int FREEZE_TICKS = 100;

	@Override
	public SkillTree tree() {
		return SkillTrees.get("snow_golem");
	}

	/** True for a pet snow golem's snowball: the snowball mixin gives it damage. */
	public static boolean isPetSnowball(Snowball snowball) {
		return snowball.getOwner() instanceof SnowGolem golem && Pets.isPet(golem);
	}

	@Override
	public void tick(ServerLevel level, Mob golem) {
		LivingEntity target = fightTarget(golem);
		if (target != null && golem.distanceToSqr(target) <= BLIZZARD_RANGE * BLIZZARD_RANGE && golem.hasLineOfSight(target)
				&& PetCooldowns.use(golem, PetStat.BLIZZARD, BLIZZARD_COOLDOWN)) {
			blizzard(level, golem, target);
		}
	}

	private static void blizzard(ServerLevel level, Mob golem, LivingEntity target) {
		double xd = target.getX() - golem.getX();
		double zd = target.getZ() - golem.getZ();
		double yo = Math.sqrt(xd * xd + zd * zd) * 0.2F;
		for (int i = 0; i < BLIZZARD_SNOWBALLS; i++) {
			// A fan from -20 to 20 degrees around the target.
			double angle = Math.toRadians(-20.0 + 40.0 * i / (BLIZZARD_SNOWBALLS - 1));
			double x = xd * Math.cos(angle) - zd * Math.sin(angle);
			double z = xd * Math.sin(angle) + zd * Math.cos(angle);
			ItemStack stack = new ItemStack(Items.SNOWBALL);
			Projectile.spawnProjectile(new Snowball(level, golem, stack), level, stack,
					projectile -> projectile.shoot(x, target.getEyeY() - 1.1F + yo - projectile.getY(), z, 1.6F, 2.0F));
		}
		level.playSound(null, golem.blockPosition(), SoundEvents.SNOW_GOLEM_SHOOT, SoundSource.NEUTRAL, 1.0F, 0.6F);
		level.sendParticles(ParticleTypes.SNOWFLAKE, golem.getX(), golem.getEyeY(), golem.getZ(), 20, 0.4, 0.4, 0.4, 0.05);
	}

	/** Cold heart: a pet snow golem no longer melts in heat, fire, rain or water. */
	@Override
	public boolean allowDamage(ServerLevel level, Mob golem, DamageSource source, float amount) {
		return !(has(golem, PetStat.COLD_HEART) && (source.is(DamageTypes.ON_FIRE) || source.is(DamageTypes.DROWN)));
	}

	/** Deep freeze: snowballs freeze and slow. */
	@Override
	public void afterHit(ServerLevel level, Mob golem, LivingEntity victim, DamageSource source, float damage) {
		if (source.getDirectEntity() instanceof Snowball && has(golem, PetStat.DEEP_FREEZE) && victim.canFreeze()) {
			victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), victim.getTicksRequiredToFreeze() + FREEZE_TICKS));
			victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), golem);
		}
	}
}
