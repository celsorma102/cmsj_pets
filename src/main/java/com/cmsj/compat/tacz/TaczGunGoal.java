package com.cmsj.compat.tacz;

import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.goal.PetGoal;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.mixin.MobAccessor;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * A pet holding a TACZ gun shoots its target in short bursts instead of using its own attack. It only takes the LOOK
 * flag, which vanilla attack goals also need, so a pet told to stay still shoots from where it is.
 */
public class TaczGunGoal extends Goal implements PetGoal {
	/** Volley: every third burst has two more bullets. */
	private static final int VOLLEY_EVERY = 3;
	private static final int VOLLEY_EXTRA = 2;
	private static final float MAX_QUICKER = 0.6F;
	/** How far along its aim a pet must be before a shot, with the types that take aim. */
	private static final float AIMED = 0.9F;
	/** No rocket while a friend (or the shooter) is this close to the target. */
	private static final double BLAST_CLEARANCE = 6.0;

	private final Mob mob;
	private ItemStack drawn = ItemStack.EMPTY;
	private int shots;
	private int pause;
	private int bursts;

	public TaczGunGoal(Mob mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Goal.Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		return TaczCompat.holdsGun(mob) && target() != null;
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	public static boolean holdsGun(Mob mob) {
		return IGun.getIGunOrNull(mob.getMainHandItem()) != null;
	}

	/** Brain mobs keep the pet goals' choice in the mob's own field. */
	private @Nullable LivingEntity target() {
		LivingEntity target = mob.getTarget();
		if (target == null) {
			target = ((MobAccessor) mob).cmsj$rawTarget();
		}
		return target != null && target.isAlive() && !Pets.sameTeam(mob, target) ? target : null;
	}

	@Override
	public void stop() {
		if (TaczCompat.enabled()) {
			try {
				IGunOperator.fromLivingEntity(mob).aim(false);
			} catch (LinkageError | RuntimeException e) {
				TaczCompat.disable(e);
			}
		}
		mob.setAggressive(false);
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		try {
			fight();
		} catch (LinkageError | RuntimeException e) {
			TaczCompat.disable(e);
		}
	}

	private void fight() {
		LivingEntity target = target();
		if (target == null) {
			return;
		}
		IGunOperator operator = IGunOperator.fromLivingEntity(mob);
		if (mob.getMainHandItem() != drawn) {
			drawn = mob.getMainHandItem();
			operator.draw(() -> mob.getMainHandItem());
		}
		hurryReload(operator);

		Vec3 aim = target.getBoundingBox().getCenter().subtract(mob.getEyePosition());
		float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
		float pitch = (float) -Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance()));
		mob.setYRot(yaw);
		mob.yBodyRot = yaw;
		mob.yHeadRot = yaw;
		mob.setXRot(pitch);

		GunProfile gun = TaczCompat.profile(mob);
		double range = TaczBonus.range(mob, gun);
		boolean clear = mob.distanceToSqr(target) <= range * range && mob.getSensing().hasLineOfSight(target);
		if (clear) {
			mob.getNavigation().stop();
		} else if (Pets.getOrder(mob) != PetOrder.STAY) {
			mob.getNavigation().moveTo(target, 1.0);
		}
		operator.aim(clear);
		// A skeleton only raises the gun when "attacking"; a zombie would lift it over its head.
		mob.setAggressive(mob instanceof AbstractSkeleton);
		if (pause > 0) {
			pause--;
			return;
		}
		if (!clear || gun.takesAim && operator.getSynAimingProgress() < AIMED || gun == GunProfile.RPG && !safeToBlast(target)) {
			return;
		}
		ShootResult result = operator.shoot(() -> pitch, () -> yaw);
		switch (result) {
			case SUCCESS -> {
				// Snipers and launchers stay at one shot.
				boolean volley = gun.burstAtTopLevel > 1 && PetSkills.stat(mob, PetStat.VOLLEY) > 0.0F && bursts % VOLLEY_EVERY == VOLLEY_EVERY - 1;
				int burst = TaczBonus.burst(mob, gun);
				if (++shots >= (volley ? burst + VOLLEY_EXTRA : burst)) {
					shots = 0;
					bursts++;
					pause = Math.round(TaczBonus.pause(mob, gun) * (1.0F - quickDraw()));
				}
			}
			case NEED_BOLT -> operator.bolt();
			case NO_AMMO -> operator.reload();
			case NOT_DRAW -> operator.draw(() -> mob.getMainHandItem());
			default -> {
			}
		}
	}

	/** True when the explosion on the target would reach neither the shooter nor anyone on its side. */
	private boolean safeToBlast(LivingEntity target) {
		return mob.distanceToSqr(target) > BLAST_CLEARANCE * BLAST_CLEARANCE && mob.level().getEntitiesOfClass(LivingEntity.class,
				target.getBoundingBox().inflate(BLAST_CLEARANCE), other -> Pets.sameTeam(mob, other)).isEmpty();
	}

	/** Quick draw: less time between bursts and a faster reload. */
	private float quickDraw() {
		return Math.min(MAX_QUICKER, PetSkills.stat(mob, PetStat.DRAW_SPEED));
	}

	/** Marksmen reload faster: the reload's start time is pushed back a little every tick. */
	private void hurryReload(IGunOperator operator) {
		ShooterDataHolder data = operator.getDataHolder();
		float faster = TaczBonus.reloadSpeed(mob) + quickDraw();
		if (faster != 0.0F && data.reloadStateType.isReloading()) {
			data.reloadTimestamp -= Math.round(50.0F * faster);
		}
	}
}
