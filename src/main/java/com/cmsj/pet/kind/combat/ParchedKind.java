package com.cmsj.pet.kind.combat;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.toggleModifier;

/** Parched: thirst, mirage and desert rider. */
public final class ParchedKind implements PetKind {
	public static final double THIRST_ARMOR = -0.2;
	public static final int THIRST_TICKS = 100;
	public static final int MIRAGE_COOLDOWN = 600;
	public static final int MIRAGE_TICKS = 60;
	public static final float RIDER_GUARD = 0.25F;
	private static final Identifier THIRST_ID = Cmsj_pets.id("thirst");

	/** Targets with less armor from Thirst -> game time it wears off. */
	private static final Map<LivingEntity, Long> PARCHED = new HashMap<>();

	@Override
	public SkillTree tree() {
		return SkillTrees.get("parched");
	}

	@Override
	public void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> PARCHED.entrySet().removeIf(entry -> {
			LivingEntity target = entry.getKey();
			if (target.isAlive() && target.level().getGameTime() < entry.getValue()) {
				return false;
			}
			toggleModifier(target, Attributes.ARMOR, THIRST_ID, THIRST_ARMOR, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, false);
			return true;
		}));
	}

	/** Thirst: a weakened target it hits loses a fifth of its armor for a while. */
	@Override
	public void afterHit(ServerLevel level, Mob parched, LivingEntity victim, DamageSource source, float damage) {
		if (!has(parched, PetStat.THIRST) || !victim.isAlive() || !victim.hasEffect(MobEffects.WEAKNESS)) {
			return;
		}
		toggleModifier(victim, Attributes.ARMOR, THIRST_ID, THIRST_ARMOR, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, true);
		PARCHED.put(victim, level.getGameTime() + THIRST_TICKS);
		level.sendParticles(ParticleTypes.WHITE_ASH, victim.getX(), victim.getY(0.6), victim.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
	}

	/** Mirage: turns invisible for a moment when hit. */
	@Override
	public void afterHurt(ServerLevel level, Mob parched, DamageSource source, float damage) {
		if (parched.isAlive() && PetCooldowns.use(parched, PetStat.MIRAGE, MIRAGE_COOLDOWN)) {
			effect(parched, MobEffects.INVISIBILITY, MIRAGE_TICKS, 0);
			level.sendParticles(ParticleTypes.CLOUD, parched.getX(), parched.getY(0.5), parched.getZ(), 15, 0.3, 0.5, 0.3, 0.02);
		}
	}

	/** Desert rider: riding a mount of its owner, it takes less damage. */
	@Override
	public float modifyDamageTaken(ServerLevel level, Mob parched, DamageSource source, float damage) {
		return riddenMount(parched) != null ? damage * (1.0F - RIDER_GUARD) : damage;
	}

	/** Desert rider: the mount it rides takes less damage too. */
	@Override
	public float modifyMountDamage(ServerLevel level, Mob parched, LivingEntity mount, DamageSource source, float damage) {
		return riddenMount(parched) == mount ? damage * (1.0F - RIDER_GUARD) : damage;
	}

	/** The pet of the same owner the parched rides, when it knows Desert rider. */
	private static @Nullable Entity riddenMount(Mob parched) {
		Entity vehicle = parched.getVehicle();
		return vehicle != null && has(parched, PetStat.DESERT_RIDER) && Pets.isPet(vehicle) && Pets.sameTeam(parched, vehicle) ? vehicle : null;
	}
}
