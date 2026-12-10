package com.cmsj.pet.kind.combat;

import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.fightTarget;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.melee;

/** Vindicator: fierce axe, breacher and onslaught. */
public final class VindicatorKind implements PetKind {
	public static final float FIERCE_CHANCE = 0.2F;
	public static final float FIERCE_MULTIPLIER = 1.5F;
	public static final int DOOR_CLOSE_DELAY = 40;
	public static final double ONSLAUGHT_DISTANCE = 4.0;
	public static final int ONSLAUGHT_COOLDOWN = 200;
	public static final int ONSLAUGHT_TICKS = 60;
	/** Doors a vindicator opened -> game time to close them again. */
	private static final Map<Door, Long> OPENED = new HashMap<>();

	private record Door(ServerLevel level, BlockPos pos) {
	}

	@Override
	public SkillTree tree() {
		return SkillTrees.get("vindicator");
	}

	@Override
	public void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Iterator<Map.Entry<Door, Long>> it = OPENED.entrySet().iterator(); it.hasNext(); ) {
				Map.Entry<Door, Long> entry = it.next();
				Door door = entry.getKey();
				if (door.level().getGameTime() < entry.getValue()) {
					continue;
				}
				BlockState state = door.level().getBlockState(door.pos());
				if (!(state.getBlock() instanceof DoorBlock block) || !state.getValue(DoorBlock.OPEN)) {
					it.remove();
				} else if (door.level().getEntitiesOfClass(LivingEntity.class, new AABB(door.pos()).expandTowards(0.0, 1.0, 0.0)).isEmpty()) {
					block.setOpen(null, door.level(), state, door.pos(), false);
					it.remove();
				} else {
					entry.setValue(door.level().getGameTime() + 20);
				}
			}
		});
	}

	@Override
	public void tick(ServerLevel level, Mob vindicator) {
		if (vindicator.tickCount % 20 == 0) {
			// Breacher: paths may go through closed doors, wooden or iron.
			boolean breacher = has(vindicator, PetStat.BREACHER);
			vindicator.getNavigation().setCanOpenDoors(breacher);
			vindicator.getNavigation().getNodeEvaluator().setCanPassDoors(true);
			vindicator.setPathfindingMalus(PathType.DOOR_IRON_CLOSED, breacher ? 0.0F : -1.0F);
			vindicator.setPathfindingMalus(PathType.DOOR_WOOD_CLOSED, breacher ? 0.0F : -1.0F);
		}
		if (vindicator.tickCount % 2 == 0 && has(vindicator, PetStat.BREACHER)) {
			openDoors(level, vindicator);
		}
		// Onslaught: charging a target, Resistance.
		LivingEntity target = fightTarget(vindicator);
		if (target != null && vindicator.distanceTo(target) > ONSLAUGHT_DISTANCE && has(vindicator, PetStat.ONSLAUGHT)
				&& PetCooldowns.use(vindicator, PetStat.ONSLAUGHT, ONSLAUGHT_COOLDOWN)) {
			effect(vindicator, MobEffects.RESISTANCE, ONSLAUGHT_TICKS, 0);
		}
	}

	/** Opens the closed doors where it stands and right in front of it. */
	private static void openDoors(ServerLevel level, Mob vindicator) {
		BlockPos feet = vindicator.blockPosition();
		for (BlockPos pos : new BlockPos[]{feet, feet.relative(vindicator.getDirection())}) {
			BlockState state = level.getBlockState(pos);
			if (state.getBlock() instanceof DoorBlock door && !state.getValue(DoorBlock.OPEN)) {
				door.setOpen(vindicator, level, state, pos, true);
				OPENED.put(new Door(level, pos.immutable()), level.getGameTime() + DOOR_CLOSE_DELAY);
			}
		}
	}

	/** Fierce axe: now and then a critical hit that also knocks a raised shield down. */
	@Override
	public float modifyDamageDealt(ServerLevel level, Mob vindicator, LivingEntity victim, DamageSource source, float damage) {
		if (!melee(source) || !has(vindicator, PetStat.FIERCE_AXE) || vindicator.getRandom().nextFloat() >= FIERCE_CHANCE) {
			return damage;
		}
		PiglinBruteKind.breakShield(victim);
		level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.5), victim.getZ(), 12, 0.3, 0.4, 0.3, 0.2);
		return damage * FIERCE_MULTIPLIER;
	}
}
