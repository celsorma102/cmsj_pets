package com.cmsj.pet.skill;

import com.cmsj.pet.PetData;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKinds;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The unique (last tier) abilities of the catalogue's skill trees, plus the allay's note attack and the horse's
 * kick. Generic skills (damage, effects on hit, guards…) live in {@link PetAbilities}.
 */
public final class PetUniques {
	public static final int HOWL_COOLDOWN = 300;
	public static final int GUARDIAN_COOLDOWN = 200;
	public static final double GUARDIAN_RANGE = 24.0;
	public static final float LOYALTY_GUARD = 0.25F;
	public static final double LOYALTY_RANGE = 8.0;
	public static final int HORDE_COOLDOWN = 600;
	public static final int HORDE_LIFE = 400;
	public static final int WEB_COOLDOWN = 160;
	public static final int WEB_TICKS = 80;
	public static final int COCOON_COOLDOWN = 1200;
	public static final double INFERNO_RADIUS = 2.5;
	public static final float INFERNO_DAMAGE = 2.0F;
	public static final float FLAME_SHIELD_DAMAGE = 2.0F;
	public static final float CYCLONE_DAMAGE = 3.0F;
	public static final double UPDRAFT_RANGE = 16.0;
	public static final int GUST_COOLDOWN = 60;
	public static final int HEALER_COOLDOWN = 160;
	public static final float HEALER_AMOUNT = 4.0F;
	public static final int ELIXIR_COOLDOWN = 600;
	public static final int SWARM_COOLDOWN = 400;
	public static final int SWARM_LIFE = 200;
	public static final int POLLINATOR_COOLDOWN = 200;
	public static final int HONEY_COOLDOWN = 600;
	public static final int LUCKY_COOLDOWN = 1200;
	public static final int TRICKSTER_COOLDOWN = 400;
	public static final int NOTE_INTERVAL = 60;
	public static final float NOTE_BASE_DAMAGE = 1.0F;
	public static final double NOTE_RANGE = 10.0;
	public static final int LULLABY_COOLDOWN = 200;
	public static final int GALLOP_COOLDOWN = 400;
	public static final float TRAMPLE_DAMAGE = 4.0F;
	public static final float RIDER_GUARD = 0.3F;
	private static final float MAX_DAMAGE_GUARD = 0.5F;

	private static final List<Item> TREASURES = List.of(Items.GOLD_NUGGET, Items.IRON_NUGGET, Items.EMERALD, Items.BONE, Items.FLINT,
			Items.STRING, Items.AMETHYST_SHARD, Items.LAPIS_LAZULI, Items.REDSTONE, Items.COAL);

	/** Pet -> ability -> game time when it is ready again. */
	private static final Map<UUID, Map<PetStat, Long>> COOLDOWNS = new HashMap<>();
	/** Victim -> pets that already ambushed it. */
	private static final Map<UUID, Set<UUID>> AMBUSHED = new HashMap<>();
	/** Victim -> game time until which it can't be trampled again. */
	private static final Map<UUID, Long> TRAMPLED = new HashMap<>();
	private static final List<Web> WEBS = new ArrayList<>();

	private record Web(ServerLevel level, BlockPos pos, long until) {
	}

	private PetUniques() {
	}

	public static void init() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(PetUniques::allowDamage);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> afterDamage(entity, source, damageTaken));
		ServerLivingEntityEvents.AFTER_DEATH.register(PetUniques::afterDeath);
		ServerTickEvents.END_SERVER_TICK.register(PetUniques::tickWorld);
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

	private static void cooldown(Mob pet, PetStat stat, int ticks) {
		COOLDOWNS.computeIfAbsent(pet.getUUID(), id -> new EnumMap<>(PetStat.class)).put(stat, pet.level().getGameTime() + com.cmsj.pet.PetConfig.cooldown(ticks));
	}

	/** Ready and has the skill: uses it (starts the cooldown) and returns true. */
	private static boolean use(Mob pet, PetStat stat, int cooldown) {
		if (has(pet, stat) && ready(pet, stat)) {
			cooldown(pet, stat, cooldown);
			return true;
		}
		return false;
	}

	private static @Nullable ServerPlayer owner(Mob pet) {
		PetData data = Pets.get(pet);
		MinecraftServer server = pet.level().getServer();
		return data == null || server == null ? null : server.getPlayerList().getPlayer(data.owner());
	}

	private static @Nullable ServerPlayer ownerNear(Mob pet, double range) {
		ServerPlayer owner = owner(pet);
		return owner != null && owner.isAlive() && owner.level() == pet.level() && owner.distanceToSqr(pet) <= range * range ? owner : null;
	}

	/** The owner's standing pets (minions included) within {@code range} of {@code center}. */
	private static List<Mob> teamPets(ServerLevel level, UUID owner, Entity center, double range) {
		return level.getEntitiesOfClass(Mob.class, center.getBoundingBox().inflate(range),
				mob -> mob.isAlive() && Pets.isPet(mob) && owner.equals(Pets.teamOf(mob)) && !PetDowned.isDowned(mob));
	}

	private static boolean isEnemyOf(Entity pet, LivingEntity entity) {
		return entity.isAlive() && !Pets.sameTeam(pet, entity) && !(entity instanceof Player)
				&& (entity instanceof Enemy || entity instanceof Mob mob && mob.getTarget() != null && Pets.sameTeam(pet, mob.getTarget()));
	}

	private static void effect(LivingEntity entity, Holder<MobEffect> effect, int ticks, int amplifier) {
		entity.addEffect(new MobEffectInstance(effect, ticks, amplifier, false, true));
	}

	// ---------------------------------------------------------------- damage

	/** Damage changes of unique abilities, called from {@link PetAbilities#modifyDamage}. */
	public static float modifyDamage(LivingEntity victim, ServerLevel level, DamageSource source, float damage) {
		Mob attacker = pet(source.getEntity());
		if (attacker != null && !Pets.sameTeam(attacker, victim)) {
			float pack = PetSkills.stat(attacker, PetStat.PACK);
			UUID team = Pets.teamOf(attacker);
			if (pack > 0.0F && team != null) {
				int others = Math.min(3, teamPets(level, team, attacker, 8.0).size() - 1);
				damage *= 1.0F + pack * Math.max(0, others);
			}
			if (has(attacker, PetStat.AMBUSH) && AMBUSHED.computeIfAbsent(victim.getUUID(), id -> new HashSet<>()).add(attacker.getUUID())) {
				damage *= 2.0F;
				level.sendParticles(ParticleTypes.SQUID_INK, victim.getX(), victim.getY(0.6), victim.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
			}
			if (has(attacker, PetStat.CYCLONE) && source.is(DamageTypeTags.IS_PROJECTILE)) {
				damage += CYCLONE_DAMAGE;
			}
			if (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC)) {
				damage *= 1.0F + PetSkills.stat(attacker, PetStat.MAGIC_DAMAGE);
			}
		}

		Mob defender = pet(victim);
		if (defender != null) {
			damage *= 1.0F - Math.min(MAX_DAMAGE_GUARD, PetSkills.stat(defender, PetStat.DAMAGE_GUARD));
			if (has(defender, PetStat.LOYALTY) && ownerNear(defender, LOYALTY_RANGE) != null) {
				damage *= 1.0F - LOYALTY_GUARD;
			}
		}

		if (victim instanceof Player player && player.getVehicle() instanceof Mob mount && Pets.isOwnedBy(mount, player)
				&& !PetDowned.isDowned(mount) && has(mount, PetStat.RIDER_GUARD)) {
			damage *= 1.0F - RIDER_GUARD;
		}
		return damage;
	}

	/** Updraft: no fall damage for an owner near a pet breeze that has it. */
	private static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
		if (victim instanceof ServerPlayer player && source.is(DamageTypeTags.IS_FALL)) {
			for (Mob pet : teamPets(player.level(), player.getUUID(), player, UPDRAFT_RANGE)) {
				if (has(pet, PetStat.UPDRAFT)) {
					player.level().sendParticles(ParticleTypes.GUST, player.getX(), player.getY(), player.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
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
		Mob attacker = pet(source.getEntity());
		if (attacker != null && !Pets.sameTeam(attacker, victim)) {
			onPetHit(level, attacker, victim, source);
		}
		Entity hitterEntity = source.getEntity();
		LivingEntity hitter = hitterEntity instanceof LivingEntity living && living != victim ? living : null;

		Mob defender = pet(victim);
		if (defender != null && defender.isAlive()) {
			onPetHurt(level, defender, hitter, source);
		}
		if (victim instanceof ServerPlayer player && hitter != null && !Pets.sameTeam(player, hitter)) {
			onOwnerHurt(level, player, hitter, source);
		}
	}

	private static void onPetHit(ServerLevel level, Mob pet, LivingEntity victim, DamageSource source) {
		boolean melee = source.getDirectEntity() == pet;
		boolean projectile = source.is(DamageTypeTags.IS_PROJECTILE);

		if (melee && victim.isAlive() && use(pet, PetStat.WEB, WEB_COOLDOWN)) {
			BlockPos pos = victim.blockPosition();
			if (level.isEmptyBlock(pos)) {
				level.setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState());
				WEBS.add(new Web(level, pos, level.getGameTime() + WEB_TICKS));
			}
		}
		if (projectile && has(pet, PetStat.INFERNO)) {
			level.sendParticles(ParticleTypes.FLAME, victim.getX(), victim.getY(0.5), victim.getZ(), 30, 1.0, 0.5, 1.0, 0.05);
			for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(INFERNO_RADIUS),
					entity -> entity != victim && isEnemyOf(pet, entity))) {
				near.igniteForSeconds(4.0F);
				near.hurtServer(level, level.damageSources().onFire(), INFERNO_DAMAGE);
			}
		}
		if (projectile && victim.isAlive() && has(pet, PetStat.CYCLONE)) {
			effect(victim, MobEffects.LEVITATION, 20, 3);
			level.sendParticles(ParticleTypes.GUST, victim.getX(), victim.getY(0.5), victim.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
		}
		if (melee && pet instanceof Bee && victim.isAlive() && use(pet, PetStat.SWARM, SWARM_COOLDOWN)) {
			PetData data = Pets.get(pet);
			if (data != null) {
				for (int i = 0; i < 2; i++) {
					PetMinions.spawn(level, EntityTypes.BEE, data.owner(), pet.position().add(i == 0 ? 0.6 : -0.6, 0.2, 0.0), SWARM_LIFE, victim);
				}
				level.playSound(null, pet.blockPosition(), SoundEvents.BEE_STING, SoundSource.NEUTRAL, 1.0F, 0.7F);
			}
		}
	}

	private static void onPetHurt(ServerLevel level, Mob pet, @Nullable LivingEntity hitter, DamageSource source) {
		boolean meleeHit = hitter != null && source.getDirectEntity() == hitter && !Pets.sameTeam(pet, hitter)
				&& !source.is(DamageTypes.THORNS);
		if (meleeHit) {
			if (has(pet, PetStat.FLAME_SHIELD)) {
				hitter.igniteForSeconds(5.0F);
				hitter.hurtServer(level, level.damageSources().onFire(), FLAME_SHIELD_DAMAGE);
				level.sendParticles(ParticleTypes.FLAME, pet.getX(), pet.getY(0.5), pet.getZ(), 20, 0.5, 0.5, 0.5, 0.05);
			}
			if (use(pet, PetStat.GUST_GUARD, GUST_COOLDOWN)) {
				hitter.knockback(1.5, pet.getX() - hitter.getX(), pet.getZ() - hitter.getZ(), source, 0.0F);
				level.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, pet.getX(), pet.getY(0.5), pet.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
				level.playSound(null, pet.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.NEUTRAL, 1.0F, 1.0F);
			}
			kick(level, pet, hitter);
		}
		float health = pet.getHealth() / pet.getMaxHealth();
		if (health < 0.3F && use(pet, PetStat.COCOON, COCOON_COOLDOWN)) {
			effect(pet, MobEffects.RESISTANCE, 60, 3);
			pet.heal(4.0F);
			level.sendParticles(ParticleTypes.ITEM_COBWEB, pet.getX(), pet.getY(0.5), pet.getZ(), 30, 0.4, 0.4, 0.4, 0.05);
		}
		if (pet.getHealth() / pet.getMaxHealth() < 0.5F && use(pet, PetStat.ELIXIR, ELIXIR_COOLDOWN)) {
			pet.heal(6.0F);
			effect(pet, MobEffects.RESISTANCE, 100, 0);
			level.playSound(null, pet.blockPosition(), SoundEvents.WITCH_DRINK, SoundSource.NEUTRAL, 1.0F, 1.0F);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pet.getX(), pet.getY(0.8), pet.getZ(), 10, 0.3, 0.3, 0.3, 0.0);
		}
		if (hitter != null && !Pets.sameTeam(pet, hitter) && use(pet, PetStat.TRICKSTER, TRICKSTER_COOLDOWN)) {
			effect(pet, MobEffects.INVISIBILITY, 60, 0);
			effect(pet, MobEffects.SPEED, 60, 1);
			for (Mob mob : level.getEntitiesOfClass(Mob.class, pet.getBoundingBox().inflate(16.0), mob -> mob.getTarget() == pet)) {
				mob.setTarget(null);
			}
			level.sendParticles(ParticleTypes.LARGE_SMOKE, pet.getX(), pet.getY(0.5), pet.getZ(), 15, 0.3, 0.3, 0.3, 0.02);
		}
	}

	/** Horse kick at a melee attacker of the horse or of its rider. */
	private static void kick(ServerLevel level, Mob horse, LivingEntity hitter) {
		float kick = PetSkills.stat(horse, PetStat.KICK);
		if (kick > 0.0F && hitter.isAlive() && ready(horse, PetStat.KICK)) {
			cooldown(horse, PetStat.KICK, 20);
			hitter.hurtServer(level, level.damageSources().mobAttack(horse), kick);
			hitter.knockback(0.8, horse.getX() - hitter.getX(), horse.getZ() - hitter.getZ(), level.damageSources().mobAttack(horse), kick);
			level.playSound(null, horse.blockPosition(), SoundEvents.HORSE_ANGRY, SoundSource.NEUTRAL, 1.0F, 1.0F);
		}
	}

	private static void onOwnerHurt(ServerLevel level, ServerPlayer owner, LivingEntity hitter, DamageSource source) {
		if (!hitter.isAlive()) {
			return;
		}
		for (Mob pet : teamPets(level, owner.getUUID(), owner, GUARDIAN_RANGE)) {
			if (!PetMinions.isMinion(pet) && use(pet, PetStat.GUARDIAN, GUARDIAN_COOLDOWN)) {
				Vec3 away = hitter.position().subtract(owner.position()).normalize();
				pet.snapTo(hitter.getX() - away.x, hitter.getY(), hitter.getZ() - away.z, pet.getYRot(), pet.getXRot());
				pet.getNavigation().stop();
				pet.setTarget(hitter);
				level.sendParticles(ParticleTypes.CRIT, pet.getX(), pet.getY(0.5), pet.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
				level.playSound(null, pet.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 0.5F, 2.0F);
			}
		}
		if (source.getDirectEntity() == hitter && owner.getVehicle() instanceof Mob mount && Pets.isOwnedBy(mount, owner) && pet(mount) != null) {
			kick(level, mount, hitter);
		}
	}

	// ---------------------------------------------------------------- death

	private static void afterDeath(LivingEntity victim, DamageSource source) {
		AMBUSHED.remove(victim.getUUID());
		TRAMPLED.remove(victim.getUUID());
		Mob killer = pet(source.getEntity());
		if (killer == null || Pets.sameTeam(killer, victim) || !(victim.level() instanceof ServerLevel level)) {
			return;
		}
		PetData data = Pets.get(killer);
		if (data == null) {
			return;
		}
		if (!PetMinions.isMinion(killer) && use(killer, PetStat.HORDE, HORDE_COOLDOWN)) {
			PetMinions.spawn(level, EntityTypes.ZOMBIE, data.owner(), victim.position(), HORDE_LIFE, null);
			level.playSound(null, victim.blockPosition(), SoundEvents.ZOMBIE_AMBIENT, SoundSource.NEUTRAL, 1.0F, 0.6F);
		}
		if (has(killer, PetStat.FEAST)) {
			ServerPlayer owner = ownerNear(killer, 32.0);
			if (owner != null) {
				owner.getFoodData().eat(2, 0.3F);
			}
			Pets.setHunger(killer, Math.min(PetData.MAX_HUNGER, Pets.getHunger(killer) + 2.0F));
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, killer.getX(), killer.getY(0.8), killer.getZ(), 6, 0.3, 0.3, 0.3, 0.0);
		}
	}

	/** Plunder: the victim of a pet with it drops its loot twice (called from the loot mixin). */
	public static boolean plunders(DamageSource source) {
		Mob killer = pet(source.getEntity());
		return killer != null && has(killer, PetStat.PLUNDER);
	}

	// ---------------------------------------------------------------- effects

	/** Resilient: immune to Poison, Weakness, Slowness and Hunger. */
	public static boolean immuneTo(LivingEntity entity, MobEffectInstance effect) {
		if (!(entity instanceof Mob mob) || !Pets.isPet(mob) || !has(mob, PetStat.RESILIENT)) {
			return false;
		}
		Holder<MobEffect> type = effect.getEffect();
		return type.is(MobEffects.POISON) || type.is(MobEffects.WEAKNESS) || type.is(MobEffects.SLOWNESS) || type.is(MobEffects.HUNGER);
	}

	/** Corrosion: harmful effects from the witch also wither the target. */
	public static void afterEffect(LivingEntity target, MobEffectInstance effect, @Nullable Entity source) {
		Mob witch = pet(source);
		if (witch != null && !effect.getEffect().value().isBeneficial() && !effect.getEffect().is(MobEffects.WITHER)
				&& !Pets.sameTeam(witch, target) && has(witch, PetStat.CORROSION)) {
			target.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 1), witch);
		}
	}

	// ---------------------------------------------------------------- over time

	/** Called every server tick for every standing pet. */
	public static void tick(Mob pet) {
		if (!(pet.level() instanceof ServerLevel level) || !pet.isAlive()) {
			return;
		}
		PetData data = Pets.get(pet);
		if (data == null) {
			return;
		}
		int time = pet.tickCount + pet.getId();
		LivingEntity target = pet.getTarget();
		boolean fighting = target != null && target.isAlive() && !Pets.sameTeam(pet, target);

		if (fighting && use(pet, PetStat.HOWL, HOWL_COOLDOWN)) {
			for (Mob ally : teamPets(level, data.owner(), pet, 12.0)) {
				effect(ally, MobEffects.STRENGTH, 160, 0);
				effect(ally, MobEffects.SPEED, 160, 0);
			}
			level.playSound(null, pet.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 0.8F, 1.8F);
		}
		if (time % 40 == 0 && has(pet, PetStat.FIRE_BLESSING)) {
			ServerPlayer owner = ownerNear(pet, 8.0);
			if (owner != null) {
				owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0, true, false));
			}
		}
		if (time % 20 == 0 && has(pet, PetStat.HEALER) && ready(pet, PetStat.HEALER)) {
			heal(level, pet, data.owner());
		}
		if (time % 20 == 0 && has(pet, PetStat.POLLINATOR) && ready(pet, PetStat.POLLINATOR)) {
			ServerPlayer owner = ownerNear(pet, 16.0);
			if (owner != null && pollinate(level, owner.blockPosition())) {
				cooldown(pet, PetStat.POLLINATOR, POLLINATOR_COOLDOWN);
			}
		}
		if (has(pet, PetStat.HONEY_AURA) && ready(pet, PetStat.HONEY_AURA)) {
			ServerPlayer owner = ownerNear(pet, 8.0);
			if (owner != null) {
				cooldown(pet, PetStat.HONEY_AURA, HONEY_COOLDOWN);
				owner.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, HONEY_COOLDOWN, 0, true, true));
				level.playSound(null, owner.blockPosition(), SoundEvents.HONEY_DRINK.value(), SoundSource.NEUTRAL, 0.6F, 1.2F);
			}
		}
		if (has(pet, PetStat.LUCKY_FIND) && ready(pet, PetStat.LUCKY_FIND) && ownerNear(pet, 16.0) != null) {
			cooldown(pet, PetStat.LUCKY_FIND, LUCKY_COOLDOWN);
			Item item = TREASURES.get(pet.getRandom().nextInt(TREASURES.size()));
			int count = item == Items.EMERALD ? 1 : 1 + pet.getRandom().nextInt(3);
			ItemEntity found = pet.spawnAtLocation(level, new ItemStack(item, count));
			if (found != null) {
				found.setNoPickUpDelay();
			}
			level.playSound(null, pet.blockPosition(), SoundEvents.FOX_SNIFF, SoundSource.NEUTRAL, 1.0F, 1.0F);
		}
		if (pet instanceof Allay && time % NOTE_INTERVAL == 0 && fighting && pet.distanceToSqr(target) <= NOTE_RANGE * NOTE_RANGE) {
			note(level, pet, target);
		}
		if (time % 20 == 0 && has(pet, PetStat.MAGNET)) {
			ServerPlayer owner = ownerNear(pet, 32.0);
			if (owner != null) {
				for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, owner.getBoundingBox().inflate(8.0),
						item -> item.isAlive() && !item.hasPickUpDelay())) {
					PetKinds.giveTo(owner, item);
				}
			}
		}
		if (time % 10 == 0 && has(pet, PetStat.LULLABY) && ready(pet, PetStat.LULLABY)) {
			lullaby(level, pet);
		}
		if (pet instanceof AbstractHorse horse && horse.getFirstPassenger() instanceof Player rider && Pets.isOwnedBy(horse, rider)) {
			tryTrample(horse);
			if (use(horse, PetStat.GALLOP, GALLOP_COOLDOWN)) {
				effect(horse, MobEffects.SPEED, 80, 2);
				level.playSound(null, horse.blockPosition(), SoundEvents.HORSE_GALLOP, SoundSource.NEUTRAL, 1.0F, 1.0F);
			}
		}
	}

	/** Healer: heals the most hurt of the owner and the owner's pets nearby, if one is below 60% health. */
	private static void heal(ServerLevel level, Mob witch, UUID owner) {
		List<LivingEntity> team = new ArrayList<>(teamPets(level, owner, witch, 10.0));
		ServerPlayer player = ownerNear(witch, 10.0);
		if (player != null) {
			team.add(player);
		}
		LivingEntity worst = null;
		for (LivingEntity member : team) {
			float share = member.getHealth() / member.getMaxHealth();
			if (share < 0.6F && (worst == null || share < worst.getHealth() / worst.getMaxHealth())) {
				worst = member;
			}
		}
		if (worst != null) {
			cooldown(witch, PetStat.HEALER, HEALER_COOLDOWN);
			worst.heal(HEALER_AMOUNT);
			level.sendParticles(ParticleTypes.HEART, worst.getX(), worst.getY(0.8), worst.getZ(), 4, 0.3, 0.3, 0.3, 0.0);
			level.playSound(null, worst.blockPosition(), SoundEvents.SPLASH_POTION_BREAK, SoundSource.NEUTRAL, 0.6F, 1.2F);
		}
	}

	/** Pollinator: crops around {@code center} grow one stage. Returns true if any grew. */
	public static boolean pollinate(ServerLevel level, BlockPos center) {
		boolean grew = false;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-6, -2, -6), center.offset(6, 2, 6))) {
			BlockState state = level.getBlockState(pos);
			if (state.getBlock() instanceof CropBlock crop && !crop.isMaxAge(state)) {
				level.setBlock(pos, crop.getStateForAge(crop.getAge(state) + 1), 2);
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.0);
				grew = true;
			}
		}
		return grew;
	}

	/** The allay's sharp note: magic damage at its target (and, with Symphony, two more enemies). */
	private static void note(ServerLevel level, Mob allay, LivingEntity target) {
		float damage = NOTE_BASE_DAMAGE + PetSkills.stat(allay, PetStat.NOTE_DAMAGE);
		List<LivingEntity> hit = new ArrayList<>();
		hit.add(target);
		if (has(allay, PetStat.SYMPHONY)) {
			for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(6.0),
					entity -> entity != target && isEnemyOf(allay, entity))) {
				if (hit.size() >= 3) {
					break;
				}
				hit.add(near);
			}
		}
		for (LivingEntity victim : hit) {
			victim.hurtServer(level, level.damageSources().indirectMagic(allay, allay), damage);
			level.sendParticles(ParticleTypes.NOTE, victim.getX(), victim.getY(1.1), victim.getZ(), 3, 0.3, 0.2, 0.3, 1.0);
		}
		level.playSound(null, allay.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 1.0F, 1.5F);
	}

	private static void lullaby(ServerLevel level, Mob allay) {
		boolean any = false;
		for (Mob mob : level.getEntitiesOfClass(Mob.class, allay.getBoundingBox().inflate(6.0), mob -> isEnemyOf(allay, mob))) {
			effect(mob, MobEffects.SLOWNESS, 60, 2);
			if (mob.getTarget() != null && Pets.sameTeam(allay, mob.getTarget())) {
				mob.setTarget(null);
			}
			any = true;
		}
		if (any) {
			cooldown(allay, PetStat.LULLABY, LULLABY_COOLDOWN);
			level.sendParticles(ParticleTypes.NOTE, allay.getX(), allay.getY(1.0), allay.getZ(), 12, 2.0, 0.5, 2.0, 1.0);
			level.playSound(null, allay.blockPosition(), SoundEvents.ALLAY_ITEM_GIVEN, SoundSource.NEUTRAL, 1.0F, 0.7F);
		}
	}

	/** Trample: a ridden pet horse running into enemies hurts and pushes them. */
	public static void tryTrample(Mob horse) {
		if (!(horse.level() instanceof ServerLevel level) || !has(horse, PetStat.TRAMPLE)) {
			return;
		}
		Vec3 motion = horse.getDeltaMovement();
		double moved = Math.max(motion.horizontalDistance(), Math.hypot(horse.getX() - horse.xo, horse.getZ() - horse.zo));
		if (moved < 0.15) {
			return;
		}
		long now = level.getGameTime();
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, horse.getBoundingBox().inflate(0.5),
				entity -> entity != horse && isEnemyOf(horse, entity))) {
			if (now < TRAMPLED.getOrDefault(victim.getUUID(), 0L)) {
				continue;
			}
			TRAMPLED.put(victim.getUUID(), now + 20);
			victim.hurtServer(level, level.damageSources().mobAttack(horse), TRAMPLE_DAMAGE);
			victim.knockback(1.0, horse.getX() - victim.getX(), horse.getZ() - victim.getZ(), level.damageSources().mobAttack(horse), TRAMPLE_DAMAGE);
		}
	}

	private static void tickWorld(MinecraftServer server) {
		if (!WEBS.isEmpty()) {
			Iterator<Web> iterator = WEBS.iterator();
			while (iterator.hasNext()) {
				Web web = iterator.next();
				if (web.level().getGameTime() >= web.until()) {
					if (web.level().getBlockState(web.pos()).is(Blocks.COBWEB)) {
						web.level().removeBlock(web.pos(), false);
					}
					iterator.remove();
				}
			}
		}
		if (server.getTickCount() % 6000 == 0) {
			AMBUSHED.clear();
			TRAMPLED.clear();
		}
	}

	/** Removes every web still standing (server stopping), so none stays in the world. */
	public static void clearWebs() {
		for (Web web : WEBS) {
			if (web.level().getBlockState(web.pos()).is(Blocks.COBWEB)) {
				web.level().removeBlock(web.pos(), false);
			}
		}
		WEBS.clear();
	}
}
