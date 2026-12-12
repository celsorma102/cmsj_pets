package com.cmsj.pet.kind.combat;

import com.cmsj.pet.PetMinions;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.fightTarget;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;
import static com.cmsj.pet.PetHelpers.teamPets;

/** Wolf: pack, howl, guardian and loyalty. */
public final class WolfKind implements PetKind {
	public static final double PACK_RANGE = 8.0;
	public static final int HOWL_COOLDOWN = 300;
	public static final double HOWL_RANGE = 12.0;
	public static final int GUARDIAN_COOLDOWN = 200;
	public static final double GUARDIAN_RANGE = 24.0;
	public static final float LOYALTY_GUARD = 0.25F;
	public static final double LOYALTY_RANGE = 8.0;

	@Override
	public SkillTree tree() {
		return SkillTrees.get("wolf");
	}

	/** Howl: going into a fight, the wolf rallies the owner's pets around. */
	@Override
	public void tick(ServerLevel level, Mob wolf) {
		UUID owner = Pets.teamOf(wolf);
		if (owner == null || fightTarget(wolf) == null || !PetCooldowns.use(wolf, PetStat.HOWL, HOWL_COOLDOWN)) {
			return;
		}
		for (Mob ally : teamPets(level, owner, wolf, HOWL_RANGE)) {
			effect(ally, MobEffects.STRENGTH, 160, 0);
			effect(ally, MobEffects.SPEED, 160, 0);
		}
		level.playSound(null, wolf.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 0.8F, 1.8F);
	}

	/** Pack: more damage for each of the owner's pets around (up to three). */
	@Override
	public float modifyDamageDealt(ServerLevel level, Mob wolf, LivingEntity victim, DamageSource source, float damage) {
		float pack = PetSkills.stat(wolf, PetStat.PACK);
		UUID owner = Pets.teamOf(wolf);
		if (pack <= 0.0F || owner == null) {
			return damage;
		}
		int others = Math.min(3, teamPets(level, owner, wolf, PACK_RANGE).size() - 1);
		return damage * (1.0F + pack * Math.max(0, others));
	}

	/** Loyalty: next to its owner, the wolf takes less damage. */
	@Override
	public float modifyDamageTaken(ServerLevel level, Mob wolf, DamageSource source, float damage) {
		return has(wolf, PetStat.LOYALTY) && nearOwner(wolf, LOYALTY_RANGE) != null ? damage * (1.0F - LOYALTY_GUARD) : damage;
	}

	/** Guardian: whoever hurts the owner finds the wolf at their side at once. */
	@Override
	public void afterOwnerHurt(ServerLevel level, Mob wolf, ServerPlayer owner, DamageSource source, float damage) {
		if (!(source.getEntity() instanceof LivingEntity hitter) || hitter == owner || !hitter.isAlive() || Pets.sameTeam(owner, hitter)
				|| PetMinions.isMinion(wolf) || wolf.distanceToSqr(owner) > GUARDIAN_RANGE * GUARDIAN_RANGE
				|| !PetCooldowns.use(wolf, PetStat.GUARDIAN, GUARDIAN_COOLDOWN)) {
			return;
		}
		Vec3 away = hitter.position().subtract(owner.position()).normalize();
		wolf.snapTo(hitter.getX() - away.x, hitter.getY(), hitter.getZ() - away.z, wolf.getYRot(), wolf.getXRot());
		wolf.getNavigation().stop();
		wolf.setTarget(hitter);
		level.sendParticles(ParticleTypes.CRIT, wolf.getX(), wolf.getY(0.5), wolf.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
		level.playSound(null, wolf.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 0.5F, 2.0F);
	}
}
