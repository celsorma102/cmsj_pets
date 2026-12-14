package com.cmsj.pet;

import net.minecraft.world.damagesource.DamageType;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.core.registries.Registries;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** Small questions every ability class asks about pets: is this a pet, who owns it, who is its enemy. */
public final class PetHelpers {
	private PetHelpers() {
	}

	/** The entity as a pet, downed or not; null when it is no pet. */
	public static @Nullable Mob anyPet(@Nullable Entity entity) {
		return entity instanceof Mob mob && Pets.isPet(mob) ? mob : null;
	}

	/** The entity as a pet that is standing (not downed); null otherwise. */
	public static @Nullable Mob standingPet(@Nullable Entity entity) {
		Mob pet = anyPet(entity);
		return pet != null && !PetDowned.isDowned(pet) ? pet : null;
	}

	/** Has the pet put at least one point in the skill behind this stat? */
	public static boolean has(Mob pet, PetStat stat) {
		return PetSkills.stat(pet, stat) > 0.0F;
	}

	/** The pet's owner, when online. */
	public static @Nullable ServerPlayer owner(Mob pet) {
		PetData data = Pets.get(pet);
		MinecraftServer server = pet.level().getServer();
		return data == null || server == null ? null : server.getPlayerList().getPlayer(data.owner());
	}

	/**
	 * A living monster, or a mob going for the pet's side; never the pet's side itself and never a player
	 * (players are fought only when they attack, through the target goals).
	 */
	public static boolean isEnemyOf(Entity pet, LivingEntity entity) {
		return entity.isAlive() && !Pets.sameTeam(pet, entity) && !(entity instanceof Player)
				&& (entity instanceof Enemy || entity instanceof Mob mob && mob.getTarget() != null && Pets.sameTeam(pet, mob.getTarget()));
	}

	/** The pet's current target, when it is alive and not on the pet's side. */
	public static @Nullable LivingEntity fightTarget(Mob pet) {
		LivingEntity target = pet.getTarget();
		return target != null && target.isAlive() && !Pets.sameTeam(pet, target) ? target : null;
	}

	/** Standing pets of {@code owner} within {@code range} of {@code center}. */
	public static List<Mob> teamPets(ServerLevel level, UUID owner, Entity center, double range) {
		return level.getEntitiesOfClass(Mob.class, center.getBoundingBox().inflate(range),
				mob -> mob.isAlive() && Pets.isPet(mob) && owner.equals(Pets.teamOf(mob)) && !PetDowned.isDowned(mob));
	}

	/** The pet's owner when alive, in the same world and within {@code range} of the pet. */
	public static @Nullable ServerPlayer nearOwner(Mob pet, double range) {
		ServerPlayer owner = owner(pet);
		return owner != null && owner.isAlive() && owner.level() == pet.level() && owner.distanceToSqr(pet) <= range * range ? owner : null;
	}

	/** A hit in close combat: the attacker itself dealt it, and it is no thorns. */
	/** TACZ's bullets: its own damage types, which it does not count as projectiles. Empty without TACZ. */
	private static final TagKey<DamageType> BULLETS = TagKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath("tacz", "bullets"));

	public static boolean bullet(DamageSource source) {
		return source.is(BULLETS);
	}

	/** An arrow, any other projectile or a bullet: what the ranged skills work on. */
	public static boolean shot(DamageSource source) {
		return source.is(DamageTypeTags.IS_PROJECTILE) || bullet(source);
	}

	public static boolean melee(DamageSource source) {
		return source.getEntity() != null && source.getDirectEntity() == source.getEntity() && !source.is(DamageTypes.THORNS);
	}

	/** Gives an effect with visible particles. */
	public static void effect(LivingEntity entity, Holder<MobEffect> effect, int ticks, int amplifier) {
		entity.addEffect(new MobEffectInstance(effect, ticks, amplifier, false, true));
	}

	/** Adds a transient attribute modifier while {@code on}, removes it otherwise. */
	public static void toggleModifier(LivingEntity entity, Holder<Attribute> attribute, Identifier id, double amount,
			AttributeModifier.Operation operation, boolean on) {
		AttributeInstance instance = entity.getAttribute(attribute);
		if (instance == null) {
			return;
		}
		if (on && !instance.hasModifier(id)) {
			instance.addTransientModifier(new AttributeModifier(id, amount, operation));
		} else if (!on && instance.hasModifier(id)) {
			instance.removeModifier(id);
		}
	}
}
