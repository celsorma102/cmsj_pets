package com.cmsj.pet.kind.sustenance;

import com.cmsj.pet.PetCategory;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetPassives;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;

/** Goat, the leader: shepherd (see {@link PetPassives}: it speeds up the others' production), war horn and mountain feet. */
public final class GoatKind extends SustenanceKind {
	public static final int WAR_HORN_COOLDOWN = 2400;
	public static final double WAR_HORN_RANGE = 24.0;

	public GoatKind() {
		super(SkillTrees.GOAT);
	}

	@Override
	public ItemStack common(Mob pet) {
		return new ItemStack(Items.RAW_COPPER);
	}

	@Override
	public ItemStack rare(Mob pet) {
		return new ItemStack(Items.RAW_IRON);
	}

	@Override
	public void tick(ServerLevel level, Mob goat) {
		if (time(goat) % 20 == 0 && has(goat, PetStat.WAR_HORN) && PetCooldowns.ready(goat, PetStat.WAR_HORN)) {
			warHorn(level, goat);
		}
	}

	/** When the owner's combat pets fight, the goat sounds its horn: Strength II and Resistance I for them. */
	private static void warHorn(ServerLevel level, Mob goat) {
		UUID owner = Pets.teamOf(goat);
		if (owner == null) {
			return;
		}
		List<Mob> fighters = PetPassives.team(level, owner, goat, aura(goat, WAR_HORN_RANGE), PetCategory.COMBAT);
		if (fighters.stream().noneMatch(mob -> mob.getTarget() != null && mob.getTarget().isAlive())) {
			return;
		}
		PetCooldowns.start(goat, PetStat.WAR_HORN, WAR_HORN_COOLDOWN);
		for (Mob fighter : fighters) {
			effect(fighter, MobEffects.STRENGTH, duration(goat, 200), 1);
			effect(fighter, MobEffects.RESISTANCE, duration(goat, 200), 0);
		}
		level.playSound(null, goat.blockPosition(), SoundEvents.GOAT_HORN_SOUND_VARIANTS.getFirst().value(), SoundSource.NEUTRAL, 4.0F, 1.0F);
	}

	/** Mountain feet: no fall damage. */
	@Override
	public boolean allowDamage(ServerLevel level, Mob goat, DamageSource source, float amount) {
		return !(has(goat, PetStat.MOUNTAIN_FEET) && source.is(DamageTypeTags.IS_FALL));
	}

	/** Mountain feet: whoever hits the goat up close is pushed back. */
	@Override
	public void afterHurt(ServerLevel level, Mob goat, DamageSource source, float damage) {
		if (has(goat, PetStat.MOUNTAIN_FEET) && source.getEntity() instanceof LivingEntity attacker && attacker != goat
				&& !Pets.sameTeam(goat, attacker) && source.getDirectEntity() == attacker) {
			attacker.knockback(1.0, goat.getX() - attacker.getX(), goat.getZ() - attacker.getZ(), source, 0.0F);
			level.playSound(null, goat.blockPosition(), SoundEvents.GOAT_RAM_IMPACT, SoundSource.NEUTRAL, 1.0F, 1.0F);
		}
	}
}
