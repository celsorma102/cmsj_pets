package com.cmsj.pet.kind.combat;

import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.isEnemyOf;
import static com.cmsj.pet.PetHelpers.melee;

/** Magma cube: hurts what it touches like the slime, plus molten landing, embers and lava core. */
public final class MagmaCubeKind implements PetKind {
	public static final double LANDING_RADIUS = 2.0;
	public static final float LANDING_SHARE = 0.5F;
	public static final int BURN_SECONDS = 3;
	public static final int EMBERS_EVERY = 5;
	public static final int LAVA_HEAL_EVERY = 10;

	/** Magma cube -> was it on the ground last tick (to see it land). */
	private static final Map<UUID, Boolean> ON_GROUND = new HashMap<>();

	@Override
	public SkillTree tree() {
		return SkillTrees.get("magma_cube");
	}

	@Override
	public void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 6000 == 0) {
				ON_GROUND.clear();
			}
		});
	}

	@Override
	public void tick(ServerLevel level, Mob pet) {
		if (!(pet instanceof AbstractCubeMob cube)) {
			return;
		}
		LivingEntity target = SlimeKind.touchTarget(cube);
		boolean onGround = cube.onGround();
		Boolean wasOnGround = ON_GROUND.put(cube.getUUID(), onGround);
		if (onGround && Boolean.FALSE.equals(wasOnGround) && target != null && has(cube, PetStat.MOLTEN_LANDING)) {
			moltenLanding(level, cube);
		}
		// Embers: enemies touching it catch fire.
		if (cube.tickCount % EMBERS_EVERY == 0 && has(cube, PetStat.EMBERS)) {
			for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, cube.getBoundingBox().inflate(0.3), entity -> isEnemyOf(cube, entity))) {
				near.igniteForSeconds(BURN_SECONDS);
			}
		}
		// Lava core: heals while in lava (magma cubes never burn).
		if (cube.isInLava() && cube.tickCount % LAVA_HEAL_EVERY == 0 && has(cube, PetStat.LAVA_CORE) && cube.getHealth() < cube.getMaxHealth()) {
			cube.heal(1.0F);
			level.sendParticles(ParticleTypes.LAVA, cube.getX(), cube.getY(0.8), cube.getZ(), 2, 0.2, 0.2, 0.2, 0.0);
		}
	}

	/** Molten landing: landing near enemies hurts and burns them. */
	private static void moltenLanding(ServerLevel level, AbstractCubeMob cube) {
		double radius = LANDING_RADIUS + cube.getBbWidth() / 2.0;
		float damage = (float) cube.getAttributeValue(Attributes.ATTACK_DAMAGE) * LANDING_SHARE;
		DamageSource source = level.damageSources().mobAttack(cube);
		boolean any = false;
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, cube.getBoundingBox().inflate(radius, 0.5, radius),
				entity -> isEnemyOf(cube, entity))) {
			near.hurtServer(level, source, damage);
			near.igniteForSeconds(BURN_SECONDS);
			any = true;
		}
		if (any) {
			level.sendParticles(ParticleTypes.FLAME, cube.getX(), cube.getY(), cube.getZ(), 40, radius / 2.0, 0.1, radius / 2.0, 0.05);
			level.playSound(null, cube.blockPosition(), SoundEvents.MAGMA_CUBE_SQUISH, SoundSource.NEUTRAL, 1.0F, 0.6F);
		}
	}

	/** Embers: whoever hits it up close catches fire. */
	@Override
	public void afterHurt(ServerLevel level, Mob cube, DamageSource source, float damage) {
		Entity attacker = source.getEntity();
		if (melee(source) && has(cube, PetStat.EMBERS) && attacker instanceof LivingEntity living && isEnemyOf(cube, living)) {
			living.igniteForSeconds(BURN_SECONDS);
		}
	}
}
