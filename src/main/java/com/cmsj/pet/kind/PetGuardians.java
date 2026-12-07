package com.cmsj.pet.kind;

import com.cmsj.pet.PetDowned;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.monster.spider.CaveSpider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The third batch of combat pets (iron golem, snow golem, cave spider, wither skeleton): their unique abilities and
 * what each mob needs to fight for its owner while keeping its vanilla attack:
 * <ul>
 *     <li>Snow golem: vanilla snowballs only hurt blazes; a pet's snowballs hurt (see the snowball mixin).</li>
 *     <li>Iron golem: no longer walks back to its village (see {@link PetKinds#prepare}).</li>
 * </ul>
 */
public final class PetGuardians {
	/** Damage of a pet snow golem's snowball before the level-1 share (so 1 at the default share). */
	public static final float SNOWBALL_DAMAGE = 2.0F;
	public static final int SLAM_COOLDOWN = 160;
	public static final double SLAM_RADIUS = 3.5;
	public static final float SLAM_SHARE = 0.5F;
	public static final int TAUNT_INTERVAL = 40;
	public static final double TAUNT_RANGE = 16.0;
	public static final int IRON_SKIN_COOLDOWN = 1200;
	public static final float IRON_SKIN_HEALTH = 0.3F;
	public static final int BLIZZARD_COOLDOWN = 120;
	public static final int BLIZZARD_SNOWBALLS = 5;
	public static final double BLIZZARD_RANGE = 16.0;
	public static final int FREEZE_TICKS = 100;
	public static final int BROOD_COOLDOWN = 400;
	public static final int BROOD_LIFE = 300;
	public static final int BROOD_SIZE = 2;
	public static final double OWNER_RANGE = 16.0;
	public static final int DECAY_MAX_AMPLIFIER = 2;
	public static final float SKULL_CHANCE = 0.15F;

	/** Pet -> ability -> game time when it is ready again. */
	private static final Map<UUID, Map<PetStat, Long>> COOLDOWNS = new HashMap<>();

	private PetGuardians() {
	}

	public static void init() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(PetGuardians::allowDamage);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> afterDamage(entity, source, damageTaken));
		ServerLivingEntityEvents.AFTER_DEATH.register(PetGuardians::afterDeath);
	}

	// ---------------------------------------------------------------- helpers

	private static @Nullable Mob pet(@Nullable Entity entity) {
		return entity instanceof Mob mob && Pets.isPet(mob) && !PetDowned.isDowned(mob) ? mob : null;
	}

	private static boolean has(Mob pet, PetStat stat) {
		return PetSkills.stat(pet, stat) > 0.0F;
	}

	public static boolean ready(Mob pet, PetStat stat) {
		Long readyAt = COOLDOWNS.getOrDefault(pet.getUUID(), Map.of()).get(stat);
		return readyAt == null || pet.level().getGameTime() >= readyAt;
	}

	/** Forgets every cooldown of a pet (tests). */
	public static void resetCooldowns(Mob pet) {
		COOLDOWNS.remove(pet.getUUID());
	}

	private static boolean use(Mob pet, PetStat stat, int cooldown) {
		if (has(pet, stat) && ready(pet, stat)) {
			COOLDOWNS.computeIfAbsent(pet.getUUID(), id -> new EnumMap<>(PetStat.class)).put(stat, pet.level().getGameTime() + com.cmsj.pet.PetConfig.cooldown(cooldown));
			return true;
		}
		return false;
	}

	private static boolean isEnemyOf(Entity pet, LivingEntity entity) {
		return entity.isAlive() && !Pets.sameTeam(pet, entity) && !(entity instanceof Player)
				&& (entity instanceof Enemy || entity instanceof Mob mob && mob.getTarget() != null && Pets.sameTeam(pet, mob.getTarget()));
	}

	private static @Nullable LivingEntity fightTarget(Mob pet) {
		LivingEntity target = pet.getTarget();
		return target != null && target.isAlive() && !Pets.sameTeam(pet, target) ? target : null;
	}

	private static @Nullable Player nearOwner(Mob pet) {
		Player owner = Pets.getOwner(pet);
		return owner != null && owner.isAlive() && owner.level() == pet.level() && owner.distanceToSqr(pet) <= OWNER_RANGE * OWNER_RANGE ? owner : null;
	}

	private static boolean melee(DamageSource source) {
		return source.getEntity() != null && source.getDirectEntity() == source.getEntity() && !source.is(DamageTypes.THORNS);
	}

	/** True for a pet snow golem's snowball: the snowball mixin gives it damage. */
	public static boolean isPetSnowball(Snowball snowball) {
		return snowball.getOwner() instanceof SnowGolem golem && Pets.isPet(golem);
	}

	// ---------------------------------------------------------------- over time

	/** Called every server tick for every standing pet (minions included). */
	public static void tick(Mob pet) {
		if (!(pet.level() instanceof ServerLevel level) || !pet.isAlive()) {
			return;
		}
		LivingEntity target = fightTarget(pet);
		if (pet instanceof IronGolem && pet.tickCount % TAUNT_INTERVAL == 0 && has(pet, PetStat.TAUNT)) {
			taunt(level, pet);
		}
		if (pet instanceof SnowGolem && target != null && pet.distanceToSqr(target) <= BLIZZARD_RANGE * BLIZZARD_RANGE
				&& pet.hasLineOfSight(target) && use(pet, PetStat.BLIZZARD, BLIZZARD_COOLDOWN)) {
			blizzard(level, pet, target);
		}
		if (pet instanceof CaveSpider && target != null && !PetMinions.isMinion(pet) && use(pet, PetStat.BROOD, BROOD_COOLDOWN)) {
			brood(level, pet, target);
		}
		if (pet.tickCount % 10 == 0) {
			if (pet instanceof CaveSpider && has(pet, PetStat.ANTIVENOM)) {
				pet.removeEffect(MobEffects.POISON);
				Player owner = nearOwner(pet);
				if (owner != null) {
					owner.removeEffect(MobEffects.POISON);
				}
			}
			if (pet instanceof WitherSkeleton && has(pet, PetStat.SOUL_SHIELD)) {
				Player owner = nearOwner(pet);
				if (owner != null) {
					owner.removeEffect(MobEffects.WITHER);
					if (owner.isOnFire() || owner.isInLava()) {
						owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, false, true));
					}
				}
			}
		}
	}

	/** Monsters going for the owner (or the owner's other pets) turn to the golem. */
	public static int taunt(ServerLevel level, Mob golem) {
		Player owner = nearOwner(golem);
		if (owner == null) {
			return 0;
		}
		int taunted = 0;
		for (Mob mob : level.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(TAUNT_RANGE), mob -> mob.isAlive()
				&& !Pets.sameTeam(golem, mob) && mob.getTarget() != null && mob.getTarget() != golem && Pets.sameTeam(golem, mob.getTarget()))) {
			mob.setTarget(golem);
			level.sendParticles(ParticleTypes.ANGRY_VILLAGER, mob.getX(), mob.getEyeY() + 0.3, mob.getZ(), 1, 0.1, 0.1, 0.1, 0.0);
			taunted++;
		}
		if (taunted > 0) {
			level.playSound(null, golem.blockPosition(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.NEUTRAL, 0.8F, 0.7F);
		}
		return taunted;
	}

	private static void blizzard(ServerLevel level, Mob golem, LivingEntity target) {
		double xd = target.getX() - golem.getX();
		double zd = target.getZ() - golem.getZ();
		double yo = Math.sqrt(xd * xd + zd * zd) * 0.2F;
		for (int i = 0; i < BLIZZARD_SNOWBALLS; i++) {
			// A fan from -20 to 20 degrees around the target.
			double angle = Math.toRadians(-20.0 + 40.0 * i / (BLIZZARD_SNOWBALLS - 1));
			double x = xd * Math.cos(angle) - zd * Math.sin(angle);
			double z = xd * Math.sin(angle) + zd * Math.cos(angle);
			ItemStack stack = new ItemStack(Items.SNOWBALL);
			Projectile.spawnProjectile(new Snowball(level, golem, stack), level, stack,
					projectile -> projectile.shoot(x, target.getEyeY() - 1.1F + yo - projectile.getY(), z, 1.6F, 2.0F));
		}
		level.playSound(null, golem.blockPosition(), SoundEvents.SNOW_GOLEM_SHOOT, SoundSource.NEUTRAL, 1.0F, 0.6F);
		level.sendParticles(ParticleTypes.SNOWFLAKE, golem.getX(), golem.getEyeY(), golem.getZ(), 20, 0.4, 0.4, 0.4, 0.05);
	}

	private static void brood(ServerLevel level, Mob spider, LivingEntity target) {
		UUID owner = Pets.teamOf(spider);
		if (owner == null) {
			return;
		}
		for (int i = 0; i < BROOD_SIZE; i++) {
			Vec3 at = spider.position().add(spider.getRandom().nextDouble() * 2.0 - 1.0, 0.0, spider.getRandom().nextDouble() * 2.0 - 1.0);
			PetMinions.spawn(level, EntityTypes.CAVE_SPIDER, owner, at, BROOD_LIFE, target);
		}
		level.playSound(null, spider.blockPosition(), SoundEvents.SPIDER_AMBIENT, SoundSource.HOSTILE, 1.0F, 1.5F);
	}

	// ---------------------------------------------------------------- damage

	/** Cold heart: a pet snow golem no longer melts in heat, fire, rain or water. */
	private static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
		return !(victim instanceof SnowGolem golem && Pets.isPet(golem) && has(golem, PetStat.COLD_HEART)
				&& (source.is(DamageTypes.ON_FIRE) || source.is(DamageTypes.DROWN)));
	}

	private static void afterDamage(LivingEntity victim, DamageSource source, float damageTaken) {
		if (!(victim.level() instanceof ServerLevel level) || damageTaken <= 0.0F) {
			return;
		}
		Mob attacker = pet(source.getEntity());
		if (attacker != null && !Pets.sameTeam(attacker, victim)) {
			if (attacker instanceof IronGolem && melee(source) && use(attacker, PetStat.SEISMIC_SLAM, SLAM_COOLDOWN)) {
				slam(level, attacker, victim, damageTaken);
			}
			if (attacker instanceof SnowGolem && source.getDirectEntity() instanceof Snowball && has(attacker, PetStat.DEEP_FREEZE) && victim.canFreeze()) {
				victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), victim.getTicksRequiredToFreeze() + FREEZE_TICKS));
				victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), attacker);
			}
			if (attacker instanceof CaveSpider && melee(source) && has(attacker, PetStat.NEUROTOXIN) && victim.isAlive()) {
				victim.addEffect(new MobEffectInstance(MobEffects.POISON, 140, 1), attacker);
				victim.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0), attacker);
			}
			if (attacker instanceof WitherSkeleton && melee(source) && has(attacker, PetStat.DECAY) && victim.isAlive()) {
				// Runs before the vanilla hit adds Wither I, which never lowers a stronger Wither.
				MobEffectInstance wither = victim.getEffect(MobEffects.WITHER);
				int amplifier = wither == null ? 0 : Math.min(DECAY_MAX_AMPLIFIER, wither.getAmplifier() + 1);
				victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, amplifier), attacker);
			}
		}

		Mob defender = pet(victim);
		if (defender instanceof IronGolem && defender.getHealth() < defender.getMaxHealth() * IRON_SKIN_HEALTH
				&& use(defender, PetStat.IRON_SKIN, IRON_SKIN_COOLDOWN)) {
			defender.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 160, 1, false, true));
			defender.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 300, 1, false, true));
			level.playSound(null, defender.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.8F, 0.8F);
		}
	}

	private static void slam(ServerLevel level, Mob golem, LivingEntity victim, float damage) {
		for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(SLAM_RADIUS),
				entity -> entity != victim && isEnemyOf(golem, entity))) {
			entity.hurtServer(level, level.damageSources().mobAttack(golem), damage * SLAM_SHARE);
			entity.setDeltaMovement(entity.getDeltaMovement().add(0.0, 0.5, 0.0));
		}
		level.sendParticles(ParticleTypes.EXPLOSION, victim.getX(), victim.getY(), victim.getZ(), 3, 1.0, 0.1, 1.0, 0.0);
		level.playSound(null, victim.blockPosition(), SoundEvents.MACE_SMASH_GROUND, SoundSource.NEUTRAL, 1.0F, 0.8F);
	}

	/** Skull collector: a kill of the wither skeleton may drop the victim's head. */
	private static void afterDeath(LivingEntity victim, DamageSource source) {
		Mob killer = pet(source.getEntity());
		if (!(killer instanceof WitherSkeleton) || !has(killer, PetStat.SKULL_COLLECTOR) || Pets.isPet(victim)
				|| !(victim.level() instanceof ServerLevel level) || killer.getRandom().nextFloat() >= SKULL_CHANCE) {
			return;
		}
		Item head = headOf(victim);
		if (head != null) {
			victim.spawnAtLocation(level, head);
		}
	}

	/** The head a mob drops, if it has one. */
	public static @Nullable Item headOf(Entity entity) {
		var type = entity.getType();
		if (type == EntityTypes.SKELETON || type == EntityTypes.STRAY || type == EntityTypes.BOGGED) {
			return Items.SKELETON_SKULL;
		}
		if (type == EntityTypes.WITHER_SKELETON) {
			return Items.WITHER_SKELETON_SKULL;
		}
		if (type == EntityTypes.ZOMBIE || type == EntityTypes.HUSK || type == EntityTypes.DROWNED) {
			return Items.ZOMBIE_HEAD;
		}
		if (type == EntityTypes.CREEPER) {
			return Items.CREEPER_HEAD;
		}
		if (type == EntityTypes.PIGLIN || type == EntityTypes.PIGLIN_BRUTE) {
			return Items.PIGLIN_HEAD;
		}
		return null;
	}
}
