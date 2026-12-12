package com.cmsj.pet.kind.mount;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetRiders;
import com.cmsj.pet.skill.PetStat;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Drowned;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.toggleModifier;

/** Zombie nautilus: dead current, drowned rider and undead body. */
public final class ZombieNautilusKind extends MountKind {
	public static final double NIGHT_BONUS = 0.2;
	public static final float KILL_HEAL = 4.0F;
	private static final Identifier DEAD_CURRENT_ID = Cmsj_pets.id("dead_current");

	public ZombieNautilusKind() {
		super("zombie_nautilus");
	}

	@Override
	public void init() {
		// Undead body: a kill by the nautilus or by whoever rides it heals it.
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			Entity killer = source.getEntity();
			if (killer == null || !(killer.level() instanceof ServerLevel level)) {
				return;
			}
			Entity mount = killer.getType() == EntityTypes.ZOMBIE_NAUTILUS ? killer : killer.getVehicle();
			if (mount instanceof Mob nautilus && mount.getType() == EntityTypes.ZOMBIE_NAUTILUS && Pets.isPet(nautilus)
					&& has(nautilus, PetStat.UNDEAD_BODY) && !Pets.sameTeam(nautilus, victim)) {
				nautilus.heal(KILL_HEAL);
				level.sendParticles(ParticleTypes.HEART, nautilus.getX(), nautilus.getEyeY(), nautilus.getZ(), 4, 0.4, 0.3, 0.4, 0.0);
			}
		});
	}

	@Override
	public void tick(ServerLevel level, Mob nautilus) {
		// Dead current: faster in water at night.
		toggleModifier(nautilus, Attributes.MOVEMENT_SPEED, DEAD_CURRENT_ID, NIGHT_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_BASE,
				nautilus.isInWater() && !level.isBrightOutside() && has(nautilus, PetStat.DEAD_CURRENT));
		// Drowned rider: a drowned of the owner rides it into the fight.
		PetRiders.jockey(level, nautilus, has(nautilus, PetStat.DROWNED_RIDER), pet -> pet instanceof Drowned);
	}

	/** Undead body: no Poison. */
	@Override
	public boolean resists(Mob nautilus, MobEffectInstance effect) {
		return has(nautilus, PetStat.UNDEAD_BODY) && effect.getEffect().is(MobEffects.POISON);
	}
}
