package com.cmsj.pet.kind.mount;

import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetMounts;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.state.BlockState;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;

/** Camel, the desert traveller for two: dune runner, oasis and sandstorm. */
public final class CamelKind extends MountKind {
	public static final double SANDSTORM_RANGE = 6.0;
	public static final int SANDSTORM_COOLDOWN = 200;

	public CamelKind() {
		super(SkillTrees.CAMEL);
	}

	@Override
	public void tick(ServerLevel level, Mob camel) {
		if (PetMounts.ownerRiding(camel) == null) {
			return;
		}
		int time = camel.tickCount + camel.getId();
		// Oasis: the riders heal.
		if (time % 40 == 0 && has(camel, PetStat.OASIS)) {
			for (Entity passenger : camel.getPassengers()) {
				if (passenger instanceof LivingEntity rider) {
					effect(rider, MobEffects.REGENERATION, 60, 0);
				}
			}
		}
		// Dune runner: faster on sand.
		if (time % 10 == 0 && has(camel, PetStat.DUNE_RUNNER)) {
			BlockState ground = camel.getBlockStateOn();
			if (ground.is(BlockTags.SAND) || ground.is(BlockTags.TERRACOTTA) || ground.is(BlockTags.BADLANDS_TERRACOTTA)) {
				effect(camel, MobEffects.SPEED, 20, 1);
			}
		}
	}

	/** Sandstorm: attacked, the camel blinds its attacker and the monsters around. */
	@Override
	protected void answer(ServerLevel level, Mob camel, LivingEntity attacker, DamageSource source) {
		if (!PetCooldowns.use(camel, PetStat.SANDSTORM, SANDSTORM_COOLDOWN)) {
			return;
		}
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, camel.getBoundingBox().inflate(SANDSTORM_RANGE),
				e -> e.isAlive() && e != camel && !Pets.sameTeam(camel, e) && !camel.hasPassenger(e) && (e == attacker || e instanceof Enemy))) {
			effect(near, MobEffects.BLINDNESS, 60, 0);
			effect(near, MobEffects.SLOWNESS, 60, 1);
		}
		level.sendParticles(ParticleTypes.WHITE_ASH, camel.getX(), camel.getY(0.5), camel.getZ(), 80, 3.0, 1.0, 3.0, 0.05);
		level.playSound(null, camel.blockPosition(), SoundEvents.SAND_BREAK, SoundSource.NEUTRAL, 1.5F, 0.6F);
	}
}
