package com.cmsj.pet.goal;

import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.Pets;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * A pet holding a shield (any item that blocks attacks) in its off hand raises it when an enemy close by is after it,
 * or when a projectile flies at it. It lowers the shield when it hits and raises it again a moment later. Blocking itself
 * (damage cut, knockback, axes disabling the shield) is vanilla's.
 * <p>
 * Pets that shoot with both hands (bow, crossbow) never block. The goal takes no flags, so it runs beside the mob's
 * own attack and movement goals.
 */
public class PetShieldGoal extends Goal implements PetGoal {
	/** How close an enemy that targets the pet must be. */
	private static final double ENEMY_RANGE = 5.0;
	/** How far an incoming projectile is seen. */
	private static final double PROJECTILE_RANGE = 12.0;
	/** Cosine of the widest angle between a projectile's flight and the line to the pet that still counts as incoming. */
	private static final double PROJECTILE_AIM = 0.9;
	private static final double MOVING = 0.01;
	private static final int CHECK_EVERY = 4;
	/** Ticks the shield stays up after the last threat. */
	private static final int HOLD_TICKS = 20;
	/** Ticks the shield stays down after a swing. */
	private static final int LOWERED_TICKS = 10;

	private final Mob mob;
	private @Nullable Entity threat;
	private int sinceCheck;
	private int holdLeft;
	private int loweredLeft;
	private int lastHit;

	public PetShieldGoal(Mob mob) {
		this.mob = mob;
		this.setFlags(EnumSet.noneOf(Goal.Flag.class));
	}

	@Override
	public boolean canUse() {
		return canBlock() && findThreat() != null;
	}

	@Override
	public boolean canContinueToUse() {
		return canBlock() && (holdLeft > 0 || threat != null);
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		threat = findThreat();
		holdLeft = HOLD_TICKS;
		sinceCheck = 0;
		loweredLeft = 0;
		lastHit = mob.getLastHurtMobTimestamp();
	}

	@Override
	public void stop() {
		lower();
		threat = null;
		holdLeft = 0;
	}

	@Override
	public void tick() {
		if (++sinceCheck >= CHECK_EVERY) {
			sinceCheck = 0;
			threat = findThreat();
			if (threat != null) {
				holdLeft = HOLD_TICKS;
			}
		}
		holdLeft--;
		if (threat != null) {
			mob.getLookControl().setLookAt(threat, 30.0F, 30.0F);
		}
		if (mob.getLastHurtMobTimestamp() != lastHit) {
			// The pet just hit something: the shield comes down for the swing.
			lastHit = mob.getLastHurtMobTimestamp();
			lower();
			loweredLeft = LOWERED_TICKS;
			return;
		}
		if (loweredLeft > 0) {
			loweredLeft--;
			return;
		}
		if (!mob.isUsingItem()) {
			mob.startUsingItem(InteractionHand.OFF_HAND);
		}
	}

	/** A fighting pet, standing, with a shield in its off hand and no two-handed weapon in its main hand. */
	private boolean canBlock() {
		if (!Pets.isPet(mob) || !PetCategory.fights(mob) || PetDowned.isDowned(mob) || !mob.isAlive()) {
			return false;
		}
		ItemStack shield = mob.getOffhandItem();
		if (!shield.has(DataComponents.BLOCKS_ATTACKS) || mob.getMainHandItem().getItem() instanceof ProjectileWeaponItem) {
			return false;
		}
		// Busy with something else in the main hand (eating, drinking).
		return !mob.isUsingItem() || mob.getUsedItemHand() == InteractionHand.OFF_HAND;
	}

	private @Nullable Entity findThreat() {
		AABB near = mob.getBoundingBox().inflate(ENEMY_RANGE);
		Entity enemy = mob.level().getEntitiesOfClass(Mob.class, near, other -> other != mob && other.isAlive()
				&& other.getTarget() == mob && !Pets.sameTeam(mob, other)).stream().findFirst().orElse(null);
		if (enemy != null) {
			return enemy;
		}
		Entity target = mob.getTarget();
		if (target != null && target.isAlive() && mob.distanceToSqr(target) < ENEMY_RANGE * ENEMY_RANGE) {
			return target;
		}
		AABB around = mob.getBoundingBox().inflate(PROJECTILE_RANGE);
		return mob.level().getEntitiesOfClass(Projectile.class, around, this::incoming).stream().findFirst().orElse(null);
	}

	private boolean incoming(Projectile projectile) {
		Entity owner = projectile.getOwner();
		if (owner != null && Pets.sameTeam(mob, owner)) {
			return false;
		}
		Vec3 motion = projectile.getDeltaMovement();
		if (motion.lengthSqr() < MOVING) {
			return false;
		}
		Vec3 toPet = mob.getEyePosition().subtract(projectile.position());
		return motion.normalize().dot(toPet.normalize()) > PROJECTILE_AIM;
	}

	private void lower() {
		if (mob.isUsingItem() && mob.getUsedItemHand() == InteractionHand.OFF_HAND) {
			mob.stopUsingItem();
		}
	}
}
