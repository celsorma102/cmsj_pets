package com.cmsj.pet.kind;

import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetConfig;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.sustenance.RabbitKind;
import com.cmsj.pet.kind.sustenance.SustenanceKind;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.level.PetProfiles;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;
import static com.cmsj.pet.PetHelpers.standingPet;

/**
 * What all sustenance (passive) pets share: they never attack. They produce items while fed (what they produce is up
 * to their {@link SustenanceKind}), and get experience from what they produce and from the fights they support.
 * Monsters hunt them; when one is hit, the owner's combat pets nearby rush to it.
 */
public final class PetPassives {
	/** Ticks between two productions, before {@link PetStat#PRODUCE_RATE}. */
	public static final int PRODUCE_TICKS = 3600;
	/** A pet needs this much hunger to produce; each production costs {@link #PRODUCE_HUNGER}. */
	public static final float MIN_HUNGER = 6.0F;
	public static final float PRODUCE_HUNGER = 2.0F;
	public static final float PRODUCE_XP = 5.0F;
	/** Share of the kill experience passive pets near a fight of their owner get. */
	public static final float SUPPORT_XP_SHARE = 0.25F;
	public static final double SUPPORT_RANGE = 16.0;
	public static final double PROTECT_RANGE = 16.0;
	public static final int PROTECT_SPEED_TICKS = 100;
	public static final float BASE_RARE_CHANCE = 0.02F;
	public static final double AURA_BASE = 8.0;

	/** Pet -> production progress in ticks. */
	private static final Map<UUID, Integer> PROGRESS = new HashMap<>();

	private PetPassives() {
	}

	public static void init() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> afterDamage(entity, source, damageTaken));
		ServerLivingEntityEvents.AFTER_DEATH.register(PetPassives::afterDeath);
	}

	// ---------------------------------------------------------------- helpers

	private static @Nullable SustenanceKind kind(Mob pet) {
		return PetKindRegistry.of(pet) instanceof SustenanceKind kind ? kind : null;
	}

	/** Base aura range plus the pet's {@link PetStat#AURA_RANGE}. */
	private static double aura(Mob pet, double base) {
		return base + PetSkills.stat(pet, PetStat.AURA_RANGE);
	}

	/** The owner's standing pets of one category (any when null) around {@code center}. */
	public static List<Mob> team(ServerLevel level, UUID owner, Entity center, double range, @Nullable PetCategory category) {
		return level.getEntitiesOfClass(Mob.class, center.getBoundingBox().inflate(range), mob -> mob.isAlive() && Pets.isPet(mob)
				&& owner.equals(Pets.teamOf(mob)) && !PetDowned.isDowned(mob) && (category == null || PetCategory.of(mob) == category));
	}

	// ---------------------------------------------------------------- production

	/** Ticks between productions for this pet. */
	public static int produceTicks(Mob pet) {
		return Math.round(PRODUCE_TICKS * PetConfig.get().productionMultiplier() * (1.0F - Math.min(0.6F, PetSkills.stat(pet, PetStat.PRODUCE_RATE))));
	}

	/** Called every server tick for every standing passive pet. */
	public static void tick(Mob pet) {
		if (!(pet.level() instanceof ServerLevel level) || !pet.isAlive() || (pet.tickCount + pet.getId()) % 20 != 0) {
			return;
		}
		PetData data = Pets.get(pet);
		if (data != null) {
			produceTick(level, pet, data.owner(), 20);
		}
	}

	private static void produceTick(ServerLevel level, Mob pet, UUID owner, int step) {
		if (Pets.getHunger(pet) < MIN_HUNGER) {
			return;
		}
		int progress = PROGRESS.merge(pet.getUUID(), herded(level, pet, owner) ? step * 2 : step, Integer::sum);
		if (progress >= produceTicks(pet)) {
			PROGRESS.put(pet.getUUID(), 0);
			produce(level, pet);
		}
	}

	/** Shepherd: a goat of the owner with the skill nearby doubles the pace of the other passive pets. */
	private static boolean herded(ServerLevel level, Mob pet, UUID owner) {
		return team(level, owner, pet, SUPPORT_RANGE + 12.0, PetCategory.SUSTENANCE).stream()
				.anyMatch(goat -> goat != pet && has(goat, PetStat.SHEPHERD) && goat.distanceTo(pet) <= aura(goat, SUPPORT_RANGE));
	}

	/** Produces once now: the mob's items, its unique extras, experience and the hunger it costs. */
	public static List<ItemStack> produce(ServerLevel level, Mob pet) {
		List<ItemStack> items = new ArrayList<>();
		SustenanceKind kind = kind(pet);
		if (kind != null) {
			float yield = PetSkills.stat(pet, PetStat.YIELD);
			int count = 1 + (int) yield + (pet.getRandom().nextFloat() < yield - (int) yield ? 1 : 0);
			for (int i = 0; i < count; i++) {
				items.add(kind.common(pet));
			}
			if (pet.getRandom().nextFloat() < BASE_RARE_CHANCE + PetSkills.stat(pet, PetStat.QUALITY)) {
				items.add(kind.rare(pet));
			}
			kind.extras(level, pet, items);
		}
		Pets.setHunger(pet, Pets.getHunger(pet) - PRODUCE_HUNGER);
		PetLevels.addXp(pet, PRODUCE_XP);
		deliver(level, pet, items);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pet.getX(), pet.getY(0.8), pet.getZ(), 6, 0.3, 0.3, 0.3, 0.0);
		level.playSound(null, pet.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.5F, 1.4F);
		return items;
	}

	/** Barn: straight to the owner nearby; Burrow: into the rabbit's chest; otherwise on the ground. */
	public static void deliver(ServerLevel level, Mob pet, List<ItemStack> items) {
		ServerPlayer owner = has(pet, PetStat.BARN) ? nearOwner(pet, 32.0) : null;
		for (ItemStack stack : items) {
			if (stack.isEmpty()) {
				continue;
			}
			if (owner != null) {
				if (!owner.getInventory().add(stack)) {
					owner.spawnAtLocation(owner.level(), stack);
				}
				continue;
			}
			if (has(pet, PetStat.BURROW)) {
				stack = RabbitKind.storeInBurrow(pet, stack);
				if (stack.isEmpty()) {
					continue;
				}
			}
			pet.spawnAtLocation(level, stack);
		}
	}

	// ---------------------------------------------------------------- hit

	/** A passive pet is hit: it runs (Flee), marks its attacker (Alarm) and the owner's fighters come. */
	private static void afterDamage(LivingEntity victim, DamageSource source, float damageTaken) {
		Mob pet = standingPet(victim);
		if (!(victim.level() instanceof ServerLevel level) || damageTaken <= 0.0F || pet == null || !PetCategory.isPassive(pet) || !pet.isAlive()) {
			return;
		}
		float flee = PetSkills.stat(pet, PetStat.FLEE);
		if (flee > 0.0F) {
			effect(pet, MobEffects.SPEED, Math.round(flee * 20.0F), 1);
		}
		UUID owner = Pets.teamOf(pet);
		if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == pet || Pets.sameTeam(pet, attacker) || owner == null) {
			return;
		}
		for (Mob guard : team(level, owner, pet, PROTECT_RANGE, PetCategory.COMBAT)) {
			effect(guard, MobEffects.SPEED, PROTECT_SPEED_TICKS, 1);
			if (Pets.mayFight(guard) && attacker.isAlive()) {
				guard.setTarget(attacker);
			}
		}
		if (has(pet, PetStat.ALARM)) {
			attacker.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0, false, false));
		}
	}

	// ---------------------------------------------------------------- experience

	/** Inspire: passive pets nearby give more experience to the owner's other pets. */
	public static float xpMultiplier(Mob pet) {
		UUID owner = Pets.teamOf(pet);
		if (owner == null || !(pet.level() instanceof ServerLevel level)) {
			return 1.0F;
		}
		float best = 0.0F;
		for (Mob passive : team(level, owner, pet, AURA_BASE + 12.0, PetCategory.SUSTENANCE)) {
			if (passive != pet && passive.distanceToSqr(pet) <= aura(passive, AURA_BASE) * aura(passive, AURA_BASE)) {
				best = Math.max(best, PetSkills.stat(passive, PetStat.INSPIRE));
			}
		}
		return 1.0F + best;
	}

	/** Passive pets near a fight their owner's side won get a share of the kill experience. */
	private static void afterDeath(LivingEntity victim, DamageSource source) {
		Entity killer = source.getEntity();
		if (!(victim.level() instanceof ServerLevel level) || killer == null || !(victim instanceof Mob || victim instanceof Player)) {
			return;
		}
		UUID owner = killer instanceof Player player ? player.getUUID() : Pets.teamOf(killer);
		if (owner == null || owner.equals(Pets.teamOf(victim))) {
			return;
		}
		for (Mob passive : team(level, owner, victim, SUPPORT_RANGE, PetCategory.SUSTENANCE)) {
			PetLevels.addXp(passive, victim.getMaxHealth() * PetProfiles.get(passive.getType()).killXp() * SUPPORT_XP_SHARE);
		}
	}

	// ---------------------------------------------------------------- tests

	/** Production progress of a pet, in ticks. */
	public static int progress(Mob pet) {
		return PROGRESS.getOrDefault(pet.getUUID(), 0);
	}

	/** Test helper: clears the production progress and cooldowns of a pet. */
	public static void resetTimers(Mob pet) {
		PROGRESS.remove(pet.getUUID());
		PetCooldowns.reset(pet);
	}

	/** Items a production would give (without the side effects), for tests. */
	public static Item commonItem(Mob pet) {
		SustenanceKind kind = kind(pet);
		return kind == null ? Items.AIR : kind.common(pet).getItem();
	}
}
