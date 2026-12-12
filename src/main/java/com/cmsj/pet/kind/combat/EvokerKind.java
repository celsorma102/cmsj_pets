package com.cmsj.pet.kind.combat;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.Pets;
import com.cmsj.pet.goal.PetGoals;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

import static com.cmsj.pet.PetHelpers.fightTarget;

/**
 * Evoker: fang storm, legion and undying pact. The vexes a pet evoker summons fight for its owner (as minions) instead
 * of attacking the player. Vanilla evokers run from players and turn blue sheep red: not
 * a pet one.
 */
public final class EvokerKind implements PetKind {
	public static final int FANG_STORM_COOLDOWN = 60;
	public static final int FANG_STORM_COUNT = 6;
	public static final int VEX_LIFE = 600;
	public static final int LEGION_EXTRA = 2;
	/** Undying pact: once every 10 minutes. */
	public static final int PACT_COOLDOWN = 12000;
	public static final double PACT_RANGE = 16.0;

	/** Vexes just summoned by a pet evoker with Legion: two more join them at the end of the tick. */
	private static final List<Vex> LEGION_QUEUE = new ArrayList<>();

	@Override
	public SkillTree tree() {
		return SkillTrees.get("evoker");
	}

	@Override
	public void prepare(Mob evoker) {
		// Vanilla evokers run from players (their owner too) and turn blue sheep red.
		((MobAccessor) evoker).cmsj$getGoalSelector().removeAllGoals(goal -> goal instanceof AvoidEntityGoal<?>
				|| goal.getClass().getSimpleName().contains("Wololo"));
	}

	@Override
	public void init() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Vex vex && !Pets.isPet(vex) && vex.getOwner() instanceof Mob evoker && Pets.isPet(evoker)) {
				adoptVex(level, vex, evoker);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!LEGION_QUEUE.isEmpty()) {
				List<Vex> queued = new ArrayList<>(LEGION_QUEUE);
				LEGION_QUEUE.clear();
				queued.forEach(EvokerKind::legion);
			}
		});
	}

	/** A vex summoned by a pet evoker fights for the evoker's owner for a while. */
	private static void adoptVex(ServerLevel level, Vex vex, Mob evoker) {
		PetData data = Pets.get(evoker);
		if (data == null) {
			return;
		}
		vex.setAttached(PetAttachments.PET, PetData.of(data.owner()));
		vex.setAttached(PetAttachments.MINION, level.getGameTime() + VEX_LIFE);
		PetGoals.apply(vex);
		PetLevels.refresh(vex);
		vex.setHealth(vex.getMaxHealth());
		LivingEntity target = fightTarget(evoker);
		if (target != null) {
			vex.setTarget(target);
		}
		if (PetCooldowns.use(evoker, PetStat.LEGION, 40)) {
			// Not while the vex is being added: the extra ones join at the end of the tick.
			LEGION_QUEUE.add(vex);
		}
	}

	private static void legion(Vex first) {
		if (!(first.level() instanceof ServerLevel level) || !(first.getOwner() instanceof Mob evoker) || !first.isAlive()) {
			return;
		}
		PetData data = Pets.get(evoker);
		if (data == null) {
			return;
		}
		for (int i = 0; i < LEGION_EXTRA; i++) {
			Mob minion = PetMinions.spawn(level, EntityTypes.VEX, data.owner(), first.position().add(i == 0 ? 0.8 : -0.8, 0.5, 0.0),
					VEX_LIFE, fightTarget(evoker));
			if (minion instanceof Vex vex) {
				vex.setOwner(evoker);
				vex.setBoundOrigin(evoker.blockPosition());
				vex.setLimitedLife(VEX_LIFE);
			}
		}
		level.playSound(null, evoker.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.NEUTRAL, 1.0F, 0.8F);
	}

	/** Spectral blades: a vex summoned by a pet evoker hits harder, by what the evoker learned. */
	public static float vexPower(Mob attacker, float damage) {
		return attacker instanceof Vex vex && vex.getOwner() instanceof Mob evoker && Pets.isPet(evoker)
				? damage * (1.0F + PetSkills.stat(evoker, PetStat.VEX_POWER)) : damage;
	}

	/** Fang storm: a bite of the fangs raises a ring of fangs around the victim. */
	@Override
	public void afterHit(ServerLevel level, Mob evoker, LivingEntity victim, DamageSource source, float damage) {
		if (!(source.getDirectEntity() instanceof EvokerFangs) || !victim.isAlive()
				|| !PetCooldowns.use(evoker, PetStat.FANG_STORM, FANG_STORM_COOLDOWN)) {
			return;
		}
		double y = victim.getY();
		for (int i = 0; i < FANG_STORM_COUNT; i++) {
			float angle = (float) (i * Math.PI * 2.0 / FANG_STORM_COUNT);
			level.addFreshEntity(new EvokerFangs(level, victim.getX() + Mth.cos(angle) * 1.6, y, victim.getZ() + Mth.sin(angle) * 1.6,
					angle, 4 + i, evoker));
		}
	}

	/** Undying pact: the owner near the evoker survives a deadly blow, like with a totem. */
	@Override
	public boolean allowOwnerDeath(ServerLevel level, Mob evoker, ServerPlayer owner, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || owner.getItemInHand(InteractionHand.MAIN_HAND).is(Items.TOTEM_OF_UNDYING)
				|| owner.getItemInHand(InteractionHand.OFF_HAND).is(Items.TOTEM_OF_UNDYING)) {
			// A real totem in hand saves the player first.
			return true;
		}
		if (evoker.distanceToSqr(owner) > PACT_RANGE * PACT_RANGE || !PetCooldowns.use(evoker, PetStat.UNDYING_PACT, PACT_COOLDOWN)) {
			return true;
		}
		owner.setHealth(1.0F);
		owner.removeAllEffects();
		owner.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
		owner.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
		owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
		level.broadcastEntityEvent(owner, (byte) 35);
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, evoker.getX(), evoker.getY(1.0), evoker.getZ(), 20, 0.3, 0.5, 0.3, 0.3);
		level.playSound(null, evoker.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.NEUTRAL, 1.0F, 1.0F);
		return false;
	}
}
