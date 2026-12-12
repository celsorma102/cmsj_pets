package com.cmsj.pet.kind.combat;

import com.cmsj.pet.PetData;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;

/**
 * Zombie: horde, feast and resilient. A pet zombie calls no reinforcements and doesn't turn into a drowned (mixins).
 */
public final class ZombieKind implements PetKind {
	public static final int HORDE_COOLDOWN = 600;
	public static final int HORDE_LIFE = 400;

	@Override
	public SkillTree tree() {
		return SkillTrees.get("zombie");
	}

	@Override
	public void afterKill(ServerLevel level, Mob zombie, LivingEntity victim, DamageSource source) {
		PetData data = Pets.get(zombie);
		if (data == null) {
			return;
		}
		// Horde: the victim rises as a zombie fighting for the owner, for a while.
		if (!PetMinions.isMinion(zombie) && PetCooldowns.use(zombie, PetStat.HORDE, HORDE_COOLDOWN)) {
			PetMinions.spawn(level, EntityTypes.ZOMBIE, data.owner(), victim.position(), HORDE_LIFE, null);
			level.playSound(null, victim.blockPosition(), SoundEvents.ZOMBIE_AMBIENT, SoundSource.NEUTRAL, 1.0F, 0.6F);
		}
		// Feast: each kill feeds the zombie and its owner.
		if (has(zombie, PetStat.FEAST)) {
			ServerPlayer owner = nearOwner(zombie, 32.0);
			if (owner != null) {
				owner.getFoodData().eat(2, 0.3F);
			}
			Pets.setHunger(zombie, Math.min(PetData.MAX_HUNGER, Pets.getHunger(zombie) + 2.0F));
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, zombie.getX(), zombie.getY(0.8), zombie.getZ(), 6, 0.3, 0.3, 0.3, 0.0);
		}
	}

	/** Resilient: immune to Poison, Weakness, Slowness and Hunger. */
	@Override
	public boolean resists(Mob zombie, MobEffectInstance effect) {
		Holder<MobEffect> type = effect.getEffect();
		return has(zombie, PetStat.RESILIENT)
				&& (type.is(MobEffects.POISON) || type.is(MobEffects.WEAKNESS) || type.is(MobEffects.SLOWNESS) || type.is(MobEffects.HUNGER));
	}
}
