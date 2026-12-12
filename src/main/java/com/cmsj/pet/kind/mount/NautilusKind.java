package com.cmsj.pet.kind.mount;

import com.cmsj.pet.PetData;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetMounts;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.teamPets;

/** Nautilus: deep dash (nautilus mixin), bubbles and shell. */
public final class NautilusKind extends MountKind {
	public static final int DEEP_DASH_COOLDOWN = 24;
	public static final double DEEP_DASH_BONUS = 1.4;
	public static final double BUBBLES_RANGE = 8.0;
	public static final float SHELL_GUARD = 0.2F;

	public NautilusKind() {
		super("nautilus");
	}

	@Override
	public void tick(ServerLevel level, Mob nautilus) {
		if (nautilus.tickCount % 20 != 0 || PetMounts.ownerRiding(nautilus) == null || !has(nautilus, PetStat.BUBBLES)) {
			return;
		}
		// Bubbles: the owner's pets around share the breath.
		PetData data = Pets.get(nautilus);
		if (data != null) {
			for (Mob pet : teamPets(level, data.owner(), nautilus, BUBBLES_RANGE)) {
				if (pet != nautilus) {
					effect(pet, MobEffects.BREATH_OF_THE_NAUTILUS, 60, 0);
				}
			}
		}
	}

	/** Deep dash: does this nautilus dash farther and more often? */
	public static boolean deepDash(Mob nautilus) {
		return Pets.isPet(nautilus) && has(nautilus, PetStat.DEEP_DASH);
	}

	/** Shell: drowned tridents don't hurt it. */
	@Override
	public boolean allowDamage(ServerLevel level, Mob nautilus, DamageSource source, float amount) {
		return !(has(nautilus, PetStat.SHELL) && source.getDirectEntity() instanceof ThrownTrident && source.getEntity() instanceof Drowned);
	}

	/** Shell: the nautilus takes less damage. */
	@Override
	protected float guard(ServerLevel level, Mob nautilus, boolean mountHit, DamageSource source, float damage) {
		return mountHit && has(nautilus, PetStat.SHELL) ? damage * (1.0F - SHELL_GUARD) : damage;
	}
}
