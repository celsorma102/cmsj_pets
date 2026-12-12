package com.cmsj.pet.kind.combat;

import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.isEnemyOf;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Polar bear: maul, frost walk and protective instinct. */
public final class PolarBearKind implements PetKind {
	public static final int MAUL_COOLDOWN = 100;
	public static final double MAUL_RADIUS = 2.5;
	public static final float MAUL_SHARE = 0.5F;
	public static final int FROST_RADIUS = 3;
	public static final double FROST_OWNER_RANGE = 16.0;
	public static final int INSTINCT_COOLDOWN = 300;
	public static final int INSTINCT_TICKS = 160;
	public static final double INSTINCT_RANGE = 16.0;

	@Override
	public SkillTree tree() {
		return SkillTrees.get("polar_bear");
	}

	@Override
	public void tick(ServerLevel level, Mob bear) {
		if (has(bear, PetStat.FROST_WALK) && (bear.tickCount + bear.getId()) % 2 == 0) {
			freeze(level, bear);
			ServerPlayer owner = nearOwner(bear, FROST_OWNER_RANGE);
			if (owner != null) {
				freeze(level, owner);
			}
		}
	}

	/** Frost walk: water around the walker's feet freezes into frosted ice, like the Frost Walker enchantment. */
	public static void freeze(ServerLevel level, LivingEntity walker) {
		if (!walker.onGround()) {
			return;
		}
		BlockPos below = walker.blockPosition().below();
		BlockState ice = Blocks.FROSTED_ICE.defaultBlockState();
		for (BlockPos pos : BlockPos.betweenClosed(below.offset(-FROST_RADIUS, 0, -FROST_RADIUS), below.offset(FROST_RADIUS, 0, FROST_RADIUS))) {
			if (pos.distSqr(below) > FROST_RADIUS * FROST_RADIUS) {
				continue;
			}
			BlockState state = level.getBlockState(pos);
			if (state.is(Blocks.WATER) && state.getFluidState().isSource() && level.getBlockState(pos.above()).isAir()) {
				BlockPos at = pos.immutable();
				level.setBlockAndUpdate(at, ice);
				level.scheduleTick(at, Blocks.FROSTED_ICE, Mth.nextInt(walker.getRandom(), 60, 120));
			}
		}
	}

	/** Maul: a bite also hurts the enemies around the victim and pushes them all back. */
	@Override
	public void afterHit(ServerLevel level, Mob bear, LivingEntity victim, DamageSource source, float damage) {
		if (source.getDirectEntity() != bear || !PetCooldowns.use(bear, PetStat.MAUL, MAUL_COOLDOWN)) {
			return;
		}
		DamageSource attack = level.damageSources().mobAttack(bear);
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(MAUL_RADIUS),
				entity -> entity != victim && isEnemyOf(bear, entity))) {
			near.hurtServer(level, attack, damage * MAUL_SHARE);
			near.knockback(0.8, victim.getX() - near.getX(), victim.getZ() - near.getZ(), attack, damage);
		}
		victim.knockback(0.8, bear.getX() - victim.getX(), bear.getZ() - victim.getZ(), attack, damage);
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, victim.getX(), victim.getY(0.5), victim.getZ(), 3, 0.8, 0.2, 0.8, 0.0);
		level.sendParticles(ParticleTypes.SNOWFLAKE, victim.getX(), victim.getY(0.5), victim.getZ(), 20, 1.0, 0.3, 1.0, 0.05);
		level.playSound(null, bear.blockPosition(), SoundEvents.POLAR_BEAR_WARNING, SoundSource.NEUTRAL, 1.0F, 0.8F);
	}

	/** Protective instinct: whoever hurts the owner makes the bear stronger and its target. */
	@Override
	public void afterOwnerHurt(ServerLevel level, Mob bear, ServerPlayer owner, DamageSource source, float damage) {
		if (!(source.getEntity() instanceof LivingEntity hitter) || hitter == owner || !hitter.isAlive() || Pets.sameTeam(owner, hitter)
				|| bear.distanceToSqr(owner) > INSTINCT_RANGE * INSTINCT_RANGE || !PetCooldowns.use(bear, PetStat.PROTECTIVE_INSTINCT, INSTINCT_COOLDOWN)) {
			return;
		}
		effect(bear, MobEffects.STRENGTH, INSTINCT_TICKS, 0);
		effect(bear, MobEffects.RESISTANCE, INSTINCT_TICKS, 0);
		bear.setTarget(hitter);
		level.sendParticles(ParticleTypes.ANGRY_VILLAGER, bear.getX(), bear.getY(1.0), bear.getZ(), 5, 0.4, 0.3, 0.4, 0.0);
		level.playSound(null, bear.blockPosition(), SoundEvents.POLAR_BEAR_WARNING, SoundSource.NEUTRAL, 1.2F, 1.0F);
	}
}
