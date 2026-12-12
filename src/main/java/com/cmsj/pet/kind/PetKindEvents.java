package com.cmsj.pet.kind;

import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.combat.EvokerKind;
import com.cmsj.pet.kind.combat.PillagerKind;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

import static com.cmsj.pet.PetHelpers.anyPet;
import static com.cmsj.pet.PetHelpers.standingPet;
import static com.cmsj.pet.PetHelpers.teamPets;

/**
 * Calls the {@link PetKind} hooks: the one place where game events reach the kinds. For every damage or death it
 * looks at the pet that attacks, the pet that is hit, and, when a player is hit, that player's pets nearby.
 */
public final class PetKindEvents {
	/** Owner hooks reach the owner's pets this far away; each kind checks its own, shorter range. */
	public static final double OWNER_RANGE = 32.0;

	private PetKindEvents() {
	}

	public static void init() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(PetKindEvents::allowDamage);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> afterDamage(entity, source, damageTaken));
		// Default phase: runs before PetDowned's phase, so these can keep a pet (or its owner) alive.
		ServerLivingEntityEvents.ALLOW_DEATH.register(PetKindEvents::allowDeath);
		ServerLivingEntityEvents.AFTER_DEATH.register(PetKindEvents::afterDeath);
		PetKindRegistry.all().forEach(PetKind::init);
	}

	private record Hooked(PetKind kind, Mob pet) {
	}

	private static Hooked hooked(PetKind kind, Mob pet) {
		return new Hooked(kind, pet);
	}

	/** The standing pet behind {@code entity} and its kind, or null. */
	private static @Nullable Hooked standing(@Nullable Entity entity) {
		Mob pet = standingPet(entity);
		PetKind kind = PetKindRegistry.of(pet);
		return pet == null || kind == null ? null : hooked(kind, pet);
	}

	/** The owner's standing pets nearby, with their kinds. */
	private static List<Hooked> ownersPets(ServerLevel level, ServerPlayer owner) {
		return teamPets(level, owner.getUUID(), owner, OWNER_RANGE).stream()
				.map(pet -> {
					PetKind kind = PetKindRegistry.of(pet);
					return kind == null ? null : hooked(kind, pet);
				})
				.filter(Objects::nonNull)
				.toList();
	}

	// ---------------------------------------------------------------- called by mixins and other classes

	public static void prepare(Mob pet) {
		PetKind kind = PetKindRegistry.of(pet);
		if (kind != null) {
			kind.prepare(pet);
		}
	}

	public static void tick(Mob pet) {
		Hooked hooked = standing(pet);
		if (hooked != null && pet.level() instanceof ServerLevel level && pet.isAlive()) {
			hooked.kind().tick(level, pet);
		}
	}

	public static boolean useItem(ServerPlayer owner, Mob pet, ItemStack stack) {
		Hooked hooked = standing(pet);
		return hooked != null && hooked.kind().useItem(owner, pet, stack);
	}

	public static boolean interact(ServerPlayer owner, Mob pet) {
		Hooked hooked = standing(pet);
		return hooked != null && hooked.kind().interact(owner, pet);
	}

	/** Called by the loot mixin: does the killer's kind make the victim drop its loot twice? */
	public static boolean doublesLoot(DamageSource source, LivingEntity victim) {
		Hooked killer = standing(source.getEntity());
		return killer != null && !Pets.sameTeam(killer.pet(), victim) && victim.level() instanceof ServerLevel level
				&& killer.kind().doublesLoot(level, killer.pet(), victim, source);
	}

	/** Called by the effect mixin: is {@code entity} a pet whose kind resists this effect? */
	public static boolean resists(LivingEntity entity, MobEffectInstance effect) {
		Mob pet = anyPet(entity);
		PetKind kind = PetKindRegistry.of(pet);
		return pet != null && kind != null && kind.resists(pet, effect);
	}

	/** Called by the effect mixin once {@code target} got an effect from {@code source}. */
	public static void afterEffect(LivingEntity target, MobEffectInstance effect, @Nullable Entity source) {
		Hooked giver = standing(source);
		if (giver != null && giver.pet() != target && !Pets.sameTeam(giver.pet(), target) && target.level() instanceof ServerLevel level) {
			giver.kind().afterEffectGiven(level, giver.pet(), target, effect);
		}
	}

	/** Called every tick for a downed pet: true when it got up on its own. */
	public static boolean getUpAlone(Mob pet, int ticksLeft) {
		PetKind kind = PetKindRegistry.of(pet);
		return kind != null && pet.level() instanceof ServerLevel level && kind.getUpAlone(level, pet, ticksLeft);
	}

	/** Damage changes of the kinds, called from {@code PetAbilities.modifyDamage}. */
	public static float modifyDamage(LivingEntity victim, ServerLevel level, DamageSource source, float damage) {
		Hooked attacker = standing(source.getEntity());
		if (attacker != null && !Pets.sameTeam(attacker.pet(), victim)) {
			damage = attacker.kind().modifyDamageDealt(level, attacker.pet(), victim, source, damage);
			damage = PillagerKind.underBanner(level, attacker.pet(), damage);
			damage = EvokerKind.vexPower(attacker.pet(), damage);
		}
		Hooked defender = standing(victim);
		if (defender != null) {
			damage = defender.kind().modifyDamageTaken(level, defender.pet(), source, damage);
		}
		for (Entity passenger : victim.getPassengers()) {
			Hooked rider = standing(passenger);
			if (rider != null) {
				damage = rider.kind().modifyMountDamage(level, rider.pet(), victim, source, damage);
			}
		}
		if (victim instanceof ServerPlayer owner) {
			for (Hooked pet : ownersPets(level, owner)) {
				damage = pet.kind().modifyOwnerDamage(level, pet.pet(), owner, source, damage);
			}
		}
		return damage;
	}

	// ---------------------------------------------------------------- game events

	private static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
		if (!(victim.level() instanceof ServerLevel level)) {
			return true;
		}
		Hooked defender = standing(victim);
		if (defender != null && !defender.kind().allowDamage(level, defender.pet(), source, amount)) {
			return false;
		}
		if (victim instanceof ServerPlayer owner) {
			for (Hooked pet : ownersPets(level, owner)) {
				if (!pet.kind().allowOwnerDamage(level, pet.pet(), owner, source, amount)) {
					return false;
				}
			}
		}
		return true;
	}

	private static void afterDamage(LivingEntity victim, DamageSource source, float damageTaken) {
		if (!(victim.level() instanceof ServerLevel level) || damageTaken <= 0.0F) {
			return;
		}
		Hooked attacker = standing(source.getEntity());
		if (attacker != null && !Pets.sameTeam(attacker.pet(), victim)) {
			attacker.kind().afterHit(level, attacker.pet(), victim, source, damageTaken);
		}
		Hooked defender = standing(victim);
		if (defender != null && defender.pet().isAlive()) {
			defender.kind().afterHurt(level, defender.pet(), source, damageTaken);
		}
		if (victim instanceof ServerPlayer owner && owner.isAlive()) {
			for (Hooked pet : ownersPets(level, owner)) {
				pet.kind().afterOwnerHurt(level, pet.pet(), owner, source, damageTaken);
			}
		}
	}

	private static boolean allowDeath(LivingEntity victim, DamageSource source, float amount) {
		if (!(victim.level() instanceof ServerLevel level)) {
			return true;
		}
		Hooked dying = standing(victim);
		if (dying != null && !dying.kind().allowDeath(level, dying.pet(), source, amount)) {
			return false;
		}
		if (victim instanceof ServerPlayer owner) {
			for (Hooked pet : ownersPets(level, owner)) {
				if (!pet.kind().allowOwnerDeath(level, pet.pet(), owner, source, amount)) {
					return false;
				}
			}
		}
		return true;
	}

	private static void afterDeath(LivingEntity victim, DamageSource source) {
		Hooked killer = standing(source.getEntity());
		if (killer != null && !Pets.sameTeam(killer.pet(), victim) && victim.level() instanceof ServerLevel level) {
			killer.kind().afterKill(level, killer.pet(), victim, source);
		}
	}
}
