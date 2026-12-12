package com.cmsj.pet.kind.combat;

import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;
import static com.cmsj.pet.PetHelpers.teamPets;

/** Witch: healer, elixir and corrosion. Its harmful potions spare the owner's side (mixin). */
public final class WitchKind implements PetKind {
	public static final int HEALER_COOLDOWN = 160;
	public static final float HEALER_AMOUNT = 4.0F;
	public static final double HEALER_RANGE = 10.0;
	public static final int ELIXIR_COOLDOWN = 600;

	@Override
	public SkillTree tree() {
		return SkillTrees.get("witch");
	}

	@Override
	public void tick(ServerLevel level, Mob witch) {
		if ((witch.tickCount + witch.getId()) % 20 == 0 && has(witch, PetStat.HEALER) && PetCooldowns.ready(witch, PetStat.HEALER)) {
			heal(level, witch);
		}
	}

	/** Healer: heals the most hurt of the owner and the owner's pets nearby, if one is below 60% health. */
	private static void heal(ServerLevel level, Mob witch) {
		UUID owner = Pets.teamOf(witch);
		if (owner == null) {
			return;
		}
		List<LivingEntity> team = new ArrayList<>(teamPets(level, owner, witch, HEALER_RANGE));
		ServerPlayer player = nearOwner(witch, HEALER_RANGE);
		if (player != null) {
			team.add(player);
		}
		LivingEntity worst = null;
		for (LivingEntity member : team) {
			float share = member.getHealth() / member.getMaxHealth();
			if (share < 0.6F && (worst == null || share < worst.getHealth() / worst.getMaxHealth())) {
				worst = member;
			}
		}
		if (worst != null) {
			PetCooldowns.start(witch, PetStat.HEALER, HEALER_COOLDOWN);
			worst.heal(HEALER_AMOUNT);
			level.sendParticles(ParticleTypes.HEART, worst.getX(), worst.getY(0.8), worst.getZ(), 4, 0.3, 0.3, 0.3, 0.0);
			level.playSound(null, worst.blockPosition(), SoundEvents.SPLASH_POTION_BREAK, SoundSource.NEUTRAL, 0.6F, 1.2F);
		}
	}

	/** Elixir: below half health, the witch drinks a potion. */
	@Override
	public void afterHurt(ServerLevel level, Mob witch, DamageSource source, float damage) {
		if (witch.getHealth() / witch.getMaxHealth() < 0.5F && PetCooldowns.use(witch, PetStat.ELIXIR, ELIXIR_COOLDOWN)) {
			witch.heal(6.0F);
			effect(witch, MobEffects.RESISTANCE, 100, 0);
			level.playSound(null, witch.blockPosition(), SoundEvents.WITCH_DRINK, SoundSource.NEUTRAL, 1.0F, 1.0F);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, witch.getX(), witch.getY(0.8), witch.getZ(), 10, 0.3, 0.3, 0.3, 0.0);
		}
	}

	/** Corrosion: harmful effects from the witch also wither the target. */
	@Override
	public void afterEffectGiven(ServerLevel level, Mob witch, LivingEntity target, MobEffectInstance effect) {
		if (!effect.getEffect().value().isBeneficial() && !effect.getEffect().is(MobEffects.WITHER) && has(witch, PetStat.CORROSION)) {
			target.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 1), witch);
		}
	}
}
