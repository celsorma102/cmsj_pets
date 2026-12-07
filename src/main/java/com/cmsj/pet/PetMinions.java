package com.cmsj.pet;

import com.cmsj.pet.goal.PetGoals;
import com.cmsj.pet.level.PetLevels;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Temporary helpers summoned by skills (Horde, Swarm). They fight on the owner's side like pets but are not in the
 * roster, give no capture and don't go down: they simply disappear when their time is up or when they die.
 */
public final class PetMinions {
	private PetMinions() {
	}

	public static boolean isMinion(Entity entity) {
		return entity.hasAttached(PetAttachments.MINION);
	}

	public static @Nullable Mob spawn(ServerLevel level, EntityType<? extends Mob> type, UUID owner, Vec3 at, int lifeTicks,
									  @Nullable LivingEntity target) {
		Mob mob = type.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (mob == null) {
			return null;
		}
		mob.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360.0F, 0.0F);
		mob.setAttached(PetAttachments.PET, PetData.of(owner));
		mob.setAttached(PetAttachments.MINION, level.getGameTime() + lifeTicks);
		PetGoals.apply(mob);
		PetLevels.refresh(mob);
		mob.setHealth(mob.getMaxHealth());
		if (target != null && target.isAlive() && !Pets.sameTeam(mob, target)) {
			mob.setTarget(target);
		}
		if (!level.addFreshEntity(mob)) {
			return null;
		}
		level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.5, at.z, 10, 0.3, 0.3, 0.3, 0.02);
		return mob;
	}

	/** Loaded again from a saved chunk: gone if its time is over, otherwise back to fighting for the owner. */
	public static void onLoad(Mob mob, ServerLevel level) {
		if (expired(mob, level)) {
			mob.discard();
		} else {
			PetGoals.apply(mob);
		}
	}

	/** Called every tick for minions. */
	public static void tick(Mob mob) {
		if (mob.level() instanceof ServerLevel level && expired(mob, level)) {
			level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY(0.5), mob.getZ(), 10, 0.3, 0.3, 0.3, 0.02);
			mob.discard();
		}
	}

	private static boolean expired(Mob mob, ServerLevel level) {
		Long until = mob.getAttached(PetAttachments.MINION);
		return until == null || level.getGameTime() >= until;
	}
}
