package com.cmsj.pet.kind.combat;

import com.cmsj.pet.PetHelpers;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;

/** Stray: piercing ice, frost arrow and eternal cold. */
public final class StrayKind implements PetKind {
	public static final float SLOWED_BONUS = 0.25F;
	public static final int FROST_EVERY = 3;
	public static final int FROST_TICKS = 20;
	/** Slowness this strong leaves no speed at all. */
	public static final int FROST_AMPLIFIER = 6;

	/** Stray -> arrows that hit since the last frost arrow. */
	private static final Map<UUID, Integer> HITS = new HashMap<>();

	@Override
	public SkillTree tree() {
		return SkillTrees.get("stray");
	}

	@Override
	public void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 6000 == 0) {
				HITS.clear();
			}
		});
	}

	/** Piercing ice: slowed targets take more arrow damage. */
	@Override
	public float modifyDamageDealt(ServerLevel level, Mob stray, LivingEntity victim, DamageSource source, float damage) {
		return has(stray, PetStat.PIERCING_ICE) && PetHelpers.shot(source) && victim.hasEffect(MobEffects.SLOWNESS)
				? damage * (1.0F + SLOWED_BONUS) : damage;
	}

	/** Frost arrow: every third arrow that hits freezes the target in place for a second. */
	@Override
	public void afterHit(ServerLevel level, Mob stray, LivingEntity victim, DamageSource source, float damage) {
		if (!PetHelpers.shot(source) || !has(stray, PetStat.FROST_ARROW) || !victim.isAlive()) {
			return;
		}
		int hits = HITS.merge(stray.getUUID(), 1, Integer::sum);
		// Bullets come much faster than arrows: twice as many are needed.
		if (hits < (PetHelpers.bullet(source) ? 2 * FROST_EVERY : FROST_EVERY)) {
			return;
		}
		HITS.remove(stray.getUUID());
		freeze(level, victim);
	}

	/** Stops {@code victim} in place for a second, frosted over. */
	public static void freeze(ServerLevel level, LivingEntity victim) {
		effect(victim, MobEffects.SLOWNESS, FROST_TICKS, FROST_AMPLIFIER);
		victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), victim.getTicksRequiredToFreeze()));
		level.sendParticles(ParticleTypes.SNOWFLAKE, victim.getX(), victim.getY(0.6), victim.getZ(), 20, 0.3, 0.5, 0.3, 0.02);
		level.playSound(null, victim.blockPosition(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.NEUTRAL, 1.0F, 1.0F);
	}

	/** Eternal cold: no Slowness. */
	@Override
	public boolean resists(Mob stray, MobEffectInstance effect) {
		return has(stray, PetStat.ETERNAL_COLD) && effect.getEffect().is(MobEffects.SLOWNESS);
	}

	/** Eternal cold: no freezing damage. */
	@Override
	public boolean allowDamage(ServerLevel level, Mob stray, DamageSource source, float amount) {
		return !(has(stray, PetStat.ETERNAL_COLD) && source.is(DamageTypeTags.IS_FREEZING));
	}
}
