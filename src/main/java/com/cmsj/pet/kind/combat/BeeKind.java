package com.cmsj.pet.kind.combat;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;

/**
 * Bee: swarm, pollinator and honey aura. A pet bee never goes home to a hive, is angry while it has a target (vanilla
 * bees only attack when angry), and its stinger grows back instead of the bee dying (see the bee mixin).
 */
public final class BeeKind implements PetKind {
	/** A stinger grows back after this many ticks (10 s), less with the Regrowth skill. */
	public static final int STINGER_REGROW_TICKS = 200;
	public static final int SWARM_COOLDOWN = 400;
	public static final int SWARM_LIFE = 200;
	public static final int POLLINATOR_COOLDOWN = 200;
	public static final int HONEY_COOLDOWN = 600;

	private static final Map<UUID, Integer> STINGER_TIMERS = new HashMap<>();

	@Override
	public SkillTree tree() {
		return SkillTrees.get("bee");
	}

	@Override
	public void prepare(Mob bee) {
		// No hive, no breeding: a pet bee stays with its owner.
		((MobAccessor) bee).cmsj$getGoalSelector().removeAllGoals(goal -> goal instanceof BreedGoal
				|| goal.getClass().getSimpleName().contains("Hive"));
	}

	@Override
	public void tick(ServerLevel level, Mob pet) {
		if (pet instanceof Bee bee && bee.getTarget() != null && bee.getTarget().isAlive() && !bee.hasStung()) {
			// Vanilla bees only attack while angry.
			bee.setTimeToRemainAngry(40L);
		}
		if ((pet.tickCount + pet.getId()) % 20 == 0 && has(pet, PetStat.POLLINATOR) && PetCooldowns.ready(pet, PetStat.POLLINATOR)) {
			ServerPlayer owner = nearOwner(pet, 16.0);
			if (owner != null && pollinate(level, owner.blockPosition())) {
				PetCooldowns.start(pet, PetStat.POLLINATOR, POLLINATOR_COOLDOWN);
			}
		}
		if (has(pet, PetStat.HONEY_AURA) && PetCooldowns.ready(pet, PetStat.HONEY_AURA)) {
			ServerPlayer owner = nearOwner(pet, 8.0);
			if (owner != null) {
				PetCooldowns.start(pet, PetStat.HONEY_AURA, HONEY_COOLDOWN);
				owner.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, HONEY_COOLDOWN, 0, true, true));
				level.playSound(null, owner.blockPosition(), SoundEvents.HONEY_DRINK.value(), SoundSource.NEUTRAL, 0.6F, 1.2F);
			}
		}
	}

	/**
	 * Called by the bee mixin each AI step while the pet bee has stung: counts until the stinger grows back.
	 *
	 * @return true when the stinger grew back
	 */
	public static boolean stingerRegrown(Bee bee) {
		int needed = Math.max(20, Math.round(STINGER_REGROW_TICKS * (1.0F - Math.min(0.75F, PetSkills.stat(bee, PetStat.STINGER)))));
		int ticks = STINGER_TIMERS.merge(bee.getUUID(), 1, Integer::sum);
		if (ticks >= needed) {
			STINGER_TIMERS.remove(bee.getUUID());
			return true;
		}
		return false;
	}

	/** Pollinator: crops around {@code center} grow one stage. Returns true if any grew. */
	public static boolean pollinate(ServerLevel level, BlockPos center) {
		boolean grew = false;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-6, -2, -6), center.offset(6, 2, 6))) {
			BlockState state = level.getBlockState(pos);
			if (state.getBlock() instanceof CropBlock crop && !crop.isMaxAge(state)) {
				level.setBlock(pos, crop.getStateForAge(crop.getAge(state) + 1), 2);
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.0);
				grew = true;
			}
		}
		return grew;
	}

	/** Swarm: a sting calls two more bees for a while. */
	@Override
	public void afterHit(ServerLevel level, Mob bee, LivingEntity victim, DamageSource source, float damage) {
		PetData data = Pets.get(bee);
		if (source.getDirectEntity() != bee || !victim.isAlive() || data == null || !PetCooldowns.use(bee, PetStat.SWARM, SWARM_COOLDOWN)) {
			return;
		}
		for (int i = 0; i < 2; i++) {
			PetMinions.spawn(level, EntityTypes.BEE, data.owner(), bee.position().add(i == 0 ? 0.6 : -0.6, 0.2, 0.0), SWARM_LIFE, victim);
		}
		level.playSound(null, bee.blockPosition(), SoundEvents.BEE_STING, SoundSource.NEUTRAL, 1.0F, 0.7F);
	}
}
