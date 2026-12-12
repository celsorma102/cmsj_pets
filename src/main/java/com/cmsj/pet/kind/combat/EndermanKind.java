package com.cmsj.pet.kind.combat;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.fightTarget;
import static com.cmsj.pet.PetHelpers.has;

/** Enderman: shadow step and void pocket. A pet enderman doesn't take blocks from the world. */
public final class EndermanKind implements PetKind {
	public static final int SHADOW_STEP_COOLDOWN = 120;
	public static final double SHADOW_STEP_MIN = 4.0;
	public static final double SHADOW_STEP_MAX = 24.0;
	/** After a shadow step, the next melee hit within this many ticks deals double damage. */
	public static final int SHADOW_STEP_WINDOW = 60;

	/** Enderman -> game time until which its next hit is doubled. */
	private static final Map<UUID, Long> SHADOW_ARMED = new HashMap<>();

	@Override
	public SkillTree tree() {
		return SkillTrees.get("enderman");
	}

	@Override
	public void prepare(Mob enderman) {
		// A pet enderman doesn't take blocks from the world (nor drop the ones it holds around).
		((MobAccessor) enderman).cmsj$getGoalSelector().removeAllGoals(goal -> goal.getClass().getSimpleName().contains("TakeBlock")
				|| goal.getClass().getSimpleName().contains("LeaveBlock"));
	}

	@Override
	public void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 6000 == 0) {
				SHADOW_ARMED.clear();
			}
		});
	}

	/** Shadow step: the enderman teleports behind its target. */
	@Override
	public void tick(ServerLevel level, Mob enderman) {
		LivingEntity target = fightTarget(enderman);
		if (target == null) {
			return;
		}
		double distance = enderman.distanceTo(target);
		if (distance > SHADOW_STEP_MIN && distance < SHADOW_STEP_MAX && PetCooldowns.use(enderman, PetStat.SHADOW_STEP, SHADOW_STEP_COOLDOWN)) {
			shadowStep(level, enderman, target);
		}
	}

	private static void shadowStep(ServerLevel level, Mob enderman, LivingEntity target) {
		Vec3 behind = target.position().subtract(Vec3.directionFromRotation(0.0F, target.getYRot()).scale(1.5));
		double fromX = enderman.getX();
		double fromY = enderman.getY();
		double fromZ = enderman.getZ();
		if (enderman instanceof Enderman ender && ender.teleport(behind.x, target.getY(), behind.z)) {
			SHADOW_ARMED.put(enderman.getUUID(), level.getGameTime() + SHADOW_STEP_WINDOW);
			enderman.lookAt(target, 180.0F, 180.0F);
			level.sendParticles(ParticleTypes.PORTAL, fromX, fromY + 1.0, fromZ, 30, 0.3, 1.0, 0.3, 0.2);
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, enderman.getX(), enderman.getY(1.0), enderman.getZ(), 30, 0.3, 1.0, 0.3, 0.05);
			level.playSound(null, enderman.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 1.0F, 0.7F);
		}
	}

	/** The first melee hit after a shadow step deals double damage. */
	@Override
	public float modifyDamageDealt(ServerLevel level, Mob enderman, LivingEntity victim, DamageSource source, float damage) {
		if (source.getDirectEntity() != enderman) {
			return damage;
		}
		Long armed = SHADOW_ARMED.remove(enderman.getUUID());
		if (armed != null && level.getGameTime() <= armed) {
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, victim.getX(), victim.getY(0.6), victim.getZ(), 20, 0.3, 0.4, 0.3, 0.1);
			return damage * 2.0F;
		}
		return damage;
	}

	/** Void pocket: an empty-handed click opens the owner's ender chest. */
	@Override
	public boolean interact(ServerPlayer owner, Mob enderman) {
		if (!has(enderman, PetStat.VOID_POCKET)) {
			return false;
		}
		owner.openMenu(new SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory, owner.getEnderChestInventory()),
				Component.translatable("container.cmsj_pets.void_pocket", enderman.getDisplayName())));
		enderman.level().playSound(null, enderman.blockPosition(), SoundEvents.ENDER_CHEST_OPEN, SoundSource.NEUTRAL, 0.6F, 1.2F);
		return true;
	}
}
