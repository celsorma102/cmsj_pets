package com.cmsj.pet.kind.combat;

import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.skeleton.Bogged;
import net.minecraft.world.level.block.Blocks;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.has;

/** Bogged: spores, harvest and swamp. */
public final class BoggedKind implements PetKind {
	public static final int REGROW_TICKS = 6000;
	public static final int SWAMP_HEAL_EVERY = 40;

	/** Sheared bogged whose mushrooms are growing back. */
	private static final Set<UUID> REGROWING = new HashSet<>();

	@Override
	public SkillTree tree() {
		return SkillTrees.get("bogged");
	}

	@Override
	public void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 72000 == 0) {
				REGROWING.clear();
			}
		});
	}

	@Override
	public void tick(ServerLevel level, Mob pet) {
		if (pet.tickCount % 20 != 0) {
			return;
		}
		// Swamp: heals in water or mud.
		if (pet.tickCount % SWAMP_HEAL_EVERY == 0 && has(pet, PetStat.SWAMP) && pet.getHealth() < pet.getMaxHealth() && inSwamp(level, pet)) {
			pet.heal(1.0F);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pet.getX(), pet.getY(0.8), pet.getZ(), 3, 0.3, 0.3, 0.3, 0.0);
		}
		if (pet instanceof Bogged bogged) {
			harvest(level, bogged);
		}
	}

	/**
	 * Harvest: mushrooms sheared off grow back after a while. The wait is a saved cooldown, started when the bogged is
	 * first seen sheared.
	 */
	private static void harvest(ServerLevel level, Bogged bogged) {
		if (!bogged.isSheared() || !has(bogged, PetStat.HARVEST)) {
			REGROWING.remove(bogged.getUUID());
			return;
		}
		if (REGROWING.add(bogged.getUUID())) {
			if (PetCooldowns.ready(bogged, PetStat.HARVEST)) {
				PetCooldowns.start(bogged, PetStat.HARVEST, REGROW_TICKS);
			}
			return;
		}
		if (PetCooldowns.ready(bogged, PetStat.HARVEST)) {
			bogged.setSheared(false);
			REGROWING.remove(bogged.getUUID());
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, bogged.getX(), bogged.getEyeY(), bogged.getZ(), 8, 0.3, 0.2, 0.3, 0.0);
		}
	}

	private static boolean inSwamp(ServerLevel level, Mob pet) {
		return pet.isInWater() || level.getBlockState(pet.blockPosition()).is(Blocks.MUD) || level.getBlockState(pet.blockPosition().below()).is(Blocks.MUD);
	}

	/** Spores: the Poison of its arrows becomes Poison II and lasts twice as long. */
	@Override
	public void afterEffectGiven(ServerLevel level, Mob bogged, LivingEntity target, MobEffectInstance effect) {
		if (has(bogged, PetStat.SPORES) && effect.getEffect().is(MobEffects.POISON) && effect.getAmplifier() == 0) {
			target.addEffect(new MobEffectInstance(MobEffects.POISON, effect.getDuration() * 2, 1), bogged);
		}
	}

	/** Swamp: no Poison. */
	@Override
	public boolean resists(Mob bogged, MobEffectInstance effect) {
		return has(bogged, PetStat.SWAMP) && effect.getEffect().is(MobEffects.POISON);
	}
}
