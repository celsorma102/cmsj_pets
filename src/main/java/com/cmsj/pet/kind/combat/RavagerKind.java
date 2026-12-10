package com.cmsj.pet.kind.combat;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.kind.PetMounts;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.cmsj.pet.PetHelpers.fightTarget;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.isEnemyOf;
import static com.cmsj.pet.PetHelpers.melee;
import static com.cmsj.pet.PetHelpers.toggleModifier;

/**
 * Ravager, the war beast: a combat pet that fights on its own and that its owner can ride and steer from the start
 * (ravager mixin). War roar, war mount and war plating.
 */
public final class RavagerKind implements PetKind {
	public static final int ROAR_COOLDOWN = 200;
	public static final double ROAR_RANGE = 4.0;
	public static final float ROAR_DAMAGE = 4.0F;
	public static final double WAR_MOUNT_REACH = 4.0;
	public static final int WAR_MOUNT_COOLDOWN = 20;
	public static final int WAR_MOUNT_MEMORY = 100;
	public static final float PLATING_GUARD = 0.3F;
	private static final Identifier PLATING_ID = Cmsj_pets.id("war_plating");

	@Override
	public SkillTree tree() {
		return SkillTrees.get("ravager");
	}

	/** The owner gets on with an empty hand. */
	@Override
	public boolean interact(ServerPlayer owner, Mob ravager) {
		if (ravager.isVehicle() || owner.isPassenger()) {
			return false;
		}
		ravager.setTarget(null);
		ravager.getNavigation().stop();
		return owner.startRiding(ravager);
	}

	@Override
	public void tick(ServerLevel level, Mob ravager) {
		toggleModifier(ravager, Attributes.KNOCKBACK_RESISTANCE, PLATING_ID, 1.0, AttributeModifier.Operation.ADD_VALUE,
				has(ravager, PetStat.WAR_PLATING));
		ServerPlayer rider = PetMounts.ownerRiding(ravager);
		if (rider != null) {
			// Its owner steers: it fights only through War mount.
			ravager.setTarget(null);
			ravager.getNavigation().stop();
			warMount(level, ravager, rider);
		}
		if (fightTarget(ravager) != null || rider != null) {
			roar(level, ravager);
		}
	}

	/** War mount: gores what its owner just attacked, when it is close. */
	private static void warMount(ServerLevel level, Mob ravager, ServerPlayer rider) {
		LivingEntity prey = rider.getLastHurtMob();
		if (prey == null || !prey.isAlive() || Pets.sameTeam(ravager, prey) || rider.tickCount - rider.getLastHurtMobTimestamp() > WAR_MOUNT_MEMORY
				|| ravager.distanceTo(prey) > WAR_MOUNT_REACH || !has(ravager, PetStat.WAR_MOUNT)) {
			return;
		}
		if (PetCooldowns.use(ravager, PetStat.WAR_MOUNT, WAR_MOUNT_COOLDOWN)) {
			ravager.doHurtTarget(level, prey);
		}
	}

	/** War roar: hurts and pushes back the enemies around. */
	private static void roar(ServerLevel level, Mob ravager) {
		if (!has(ravager, PetStat.WAR_ROAR) || !PetCooldowns.ready(ravager, PetStat.WAR_ROAR)) {
			return;
		}
		List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, ravager.getBoundingBox().inflate(ROAR_RANGE),
				entity -> isEnemyOf(ravager, entity));
		if (near.isEmpty()) {
			return;
		}
		PetCooldowns.start(ravager, PetStat.WAR_ROAR, ROAR_COOLDOWN);
		for (LivingEntity enemy : near) {
			enemy.hurtServer(level, level.damageSources().mobAttack(ravager), ROAR_DAMAGE);
			Vec3 away = enemy.position().subtract(ravager.position()).multiply(1.0, 0.0, 1.0).normalize();
			enemy.push(away.x, 0.3, away.z);
			enemy.syncVelocity = true;
		}
		level.sendParticles(ParticleTypes.POOF, ravager.getX(), ravager.getY(0.5), ravager.getZ(), 30, 2.0, 0.5, 2.0, 0.05);
		ravager.playSound(SoundEvents.RAVAGER_ROAR, 1.5F, 1.0F);
	}

	/** War plating: melee hurts less. */
	@Override
	public float modifyDamageTaken(ServerLevel level, Mob ravager, DamageSource source, float damage) {
		return melee(source) && has(ravager, PetStat.WAR_PLATING) ? damage * (1.0F - PLATING_GUARD) : damage;
	}
}
