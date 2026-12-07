package com.cmsj.pet.kind;

import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The second batch of sustenance pets (sniffer, cat, axolotl, armadillo, mooshroom, parrot): their unique abilities.
 * Their production items live with the others in {@link PetPassives}.
 */
public final class PetCompanions {
	public static final float EXTRA_CHANCE = 0.35F;
	public static final double AURA = 16.0;
	public static final float ANCIENT_BULK_GUARD = 0.25F;
	public static final int NINE_LIVES_COOLDOWN = 6000;
	public static final float ARMOR_SMITH_SHARE = 0.1F;
	public static final float SHELL_GUARD_HEALTH = 0.4F;
	public static final int SHELL_GUARD_COOLDOWN = 1200;
	public static final float SPIKED_SHELL_DAMAGE = 2.0F;
	public static final int MUSHROOM_FEAST_INTERVAL = 200;
	public static final int SPORE_CLOUD_COOLDOWN = 200;
	public static final float EVASIVE_FLIGHT_CHANCE = 0.4F;

	private static final List<Item> SHERDS = List.of(Items.ARCHER_POTTERY_SHERD, Items.ARMS_UP_POTTERY_SHERD, Items.PRIZE_POTTERY_SHERD,
			Items.SKULL_POTTERY_SHERD, Items.SNORT_POTTERY_SHERD);
	/** What vanilla cats bring their owner in the morning. */
	private static final List<Item> CAT_GIFTS = List.of(Items.RABBIT_HIDE, Items.RABBIT_FOOT, Items.CHICKEN, Items.FEATHER, Items.ROTTEN_FLESH,
			Items.STRING, Items.PHANTOM_MEMBRANE);
	private static final List<Item> SEA_TREASURES = List.of(Items.NAUTILUS_SHELL, Items.PRISMARINE_CRYSTALS, Items.SEA_PICKLE, Items.TROPICAL_FISH);
	private static final List<Holder<MobEffect>> STEW_EFFECTS = List.of(MobEffects.NIGHT_VISION, MobEffects.SATURATION, MobEffects.REGENERATION,
			MobEffects.JUMP_BOOST, MobEffects.FIRE_RESISTANCE);

	private static final Map<UUID, Map<PetStat, Long>> COOLDOWNS = new HashMap<>();

	private PetCompanions() {
	}

	/** Must be registered before {@code PetDowned}: Nine lives keeps the cat standing. */
	public static void init() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(PetCompanions::allowDamage);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> afterDamage(entity, source, damageTaken));
		ServerLivingEntityEvents.ALLOW_DEATH.register(PetCompanions::allowDeath);
	}

	// ---------------------------------------------------------------- helpers

	private static @Nullable Mob pet(@Nullable Entity entity) {
		return entity instanceof Mob mob && Pets.isPet(mob) && PetCategory.isPassive(mob) && !PetDowned.isDowned(mob) ? mob : null;
	}

	private static boolean has(Mob pet, PetStat stat) {
		return PetSkills.stat(pet, stat) > 0.0F;
	}

	public static boolean ready(Mob pet, PetStat stat) {
		Long readyAt = COOLDOWNS.getOrDefault(pet.getUUID(), Map.of()).get(stat);
		return readyAt == null || pet.level().getGameTime() >= readyAt;
	}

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

	private static double aura(Mob pet) {
		return AURA + PetSkills.stat(pet, PetStat.AURA_RANGE);
	}

	private static int duration(Mob pet, int ticks) {
		return Math.round(ticks * (1.0F + PetSkills.stat(pet, PetStat.BUFF_DURATION)));
	}

	private static @Nullable ServerPlayer ownerNear(Mob pet, double range) {
		PetData data = Pets.get(pet);
		MinecraftServer server = pet.level().getServer();
		ServerPlayer owner = data == null || server == null ? null : server.getPlayerList().getPlayer(data.owner());
		return owner != null && owner.isAlive() && owner.level() == pet.level() && owner.distanceToSqr(pet) <= range * range ? owner : null;
	}

	private static void effect(LivingEntity entity, Holder<MobEffect> effect, int ticks, int amplifier) {
		entity.addEffect(new MobEffectInstance(effect, ticks, amplifier, true, true));
	}

	private static <T> T pick(Mob pet, List<T> list) {
		return list.get(pet.getRandom().nextInt(list.size()));
	}

	// ---------------------------------------------------------------- production

	/** The production uniques: extra items, or work on the owner's gear. Called from {@link PetPassives#produce}. */
	public static void extras(ServerLevel level, Mob pet, List<ItemStack> items) {
		boolean lucky = pet.getRandom().nextFloat() < EXTRA_CHANCE;
		if (has(pet, PetStat.ANCIENT_DIG) && lucky) {
			items.add(new ItemStack(pick(pet, SHERDS)));
			level.playSound(null, pet.blockPosition(), SoundEvents.SNIFFER_DIGGING, SoundSource.NEUTRAL, 1.0F, 1.0F);
		}
		if (has(pet, PetStat.HUNTER_GIFT)) {
			items.add(new ItemStack(pick(pet, CAT_GIFTS)));
		}
		if (has(pet, PetStat.PEARL_DIVER) && lucky) {
			items.add(new ItemStack(pick(pet, SEA_TREASURES)));
		}
		if (has(pet, PetStat.SUSPICIOUS_STEW) && lucky) {
			items.add(suspiciousStew(pet));
		}
		if (has(pet, PetStat.PIRATE_LOOT)) {
			items.add(pirateLoot(pet));
		}
		if (has(pet, PetStat.ARMOR_SMITH)) {
			ServerPlayer owner = ownerNear(pet, 32.0);
			if (owner != null) {
				repairArmor(level, owner);
			}
		}
	}

	public static ItemStack suspiciousStew(Mob pet) {
		Holder<MobEffect> effect = pick(pet, STEW_EFFECTS);
		ItemStack stew = new ItemStack(Items.SUSPICIOUS_STEW);
		int ticks = effect == MobEffects.SATURATION ? 10 : duration(pet, 200);
		stew.set(DataComponents.SUSPICIOUS_STEW_EFFECTS, new SuspiciousStewEffects(List.of(new SuspiciousStewEffects.Entry(effect, ticks))));
		return stew;
	}

	private static ItemStack pirateLoot(Mob pet) {
		float roll = pet.getRandom().nextFloat();
		if (roll < 0.01F) {
			return new ItemStack(Items.DIAMOND);
		}
		if (roll < 0.06F) {
			return new ItemStack(Items.GOLD_INGOT);
		}
		if (roll < 0.2F) {
			return new ItemStack(Items.EMERALD);
		}
		return roll < 0.5F ? new ItemStack(Items.IRON_NUGGET, 4) : new ItemStack(Items.GOLD_NUGGET, 3);
	}

	/** Armor smith: the owner's most worn armor piece gets back 10% of its durability. Returns true if one was mended. */
	public static boolean repairArmor(ServerLevel level, ServerPlayer owner) {
		ItemStack worst = ItemStack.EMPTY;
		for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
			ItemStack stack = owner.getItemBySlot(slot);
			if (stack.isDamaged() && (worst.isEmpty() || stack.getDamageValue() * worst.getMaxDamage() > worst.getDamageValue() * stack.getMaxDamage())) {
				worst = stack;
			}
		}
		if (worst.isEmpty()) {
			return false;
		}
		worst.setDamageValue(Math.max(0, worst.getDamageValue() - Math.max(1, Math.round(worst.getMaxDamage() * ARMOR_SMITH_SHARE))));
		level.sendParticles(ParticleTypes.WAX_OFF, owner.getX(), owner.getY(1.0), owner.getZ(), 10, 0.3, 0.5, 0.3, 0.0);
		level.playSound(null, owner.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.3F, 1.6F);
		return true;
	}

	// ---------------------------------------------------------------- over time

	/** Called every server tick for every standing passive pet. */
	public static void tick(Mob pet) {
		if (!(pet.level() instanceof ServerLevel level) || !pet.isAlive()) {
			return;
		}
		int time = pet.tickCount + pet.getId();
		if (time % 40 == 0 && has(pet, PetStat.DIG_BUDDY)) {
			ServerPlayer owner = ownerNear(pet, aura(pet));
			if (owner != null) {
				effect(owner, MobEffects.HASTE, 60, 0);
			}
		}
		if (time % 10 == 0 && has(pet, PetStat.CREEPER_WARD)) {
			creeperWard(level, pet);
		}
		if (time % 20 == 0 && has(pet, PetStat.TIDAL_BLESSING)) {
			ServerPlayer owner = ownerNear(pet, aura(pet));
			if (owner != null && owner.isInWater()) {
				effect(owner, MobEffects.WATER_BREATHING, 100, 0);
				effect(owner, MobEffects.DOLPHINS_GRACE, 100, 0);
				effect(owner, MobEffects.REGENERATION, 60, 0);
			}
		}
		if (pet instanceof Axolotl axolotl && time % 20 == 0 && has(pet, PetStat.HYDRATED)) {
			axolotl.rehydrate();
		}
		if (time % MUSHROOM_FEAST_INTERVAL == 0 && has(pet, PetStat.MUSHROOM_FEAST)) {
			mushroomFeast(level, pet);
		}
		if (time % 40 == 0 && has(pet, PetStat.LOOKOUT)) {
			lookout(level, pet);
		}
	}

	/** Creeper ward: creepers and phantoms near the owner calm down, like around vanilla cats. */
	public static void creeperWard(ServerLevel level, Mob cat) {
		ServerPlayer owner = ownerNear(cat, 32.0);
		if (owner == null) {
			return;
		}
		for (Mob mob : level.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(aura(cat)),
				mob -> (mob instanceof Creeper || mob instanceof Phantom) && mob.isAlive() && !Pets.isPet(mob))) {
			if (mob instanceof Creeper creeper) {
				creeper.setSwellDir(-1);
			}
			if (mob.getTarget() != null && Pets.sameTeam(owner, mob.getTarget())) {
				mob.setTarget(null);
				level.sendParticles(ParticleTypes.ANGRY_VILLAGER, mob.getX(), mob.getY(1.0), mob.getZ(), 2, 0.2, 0.2, 0.2, 0.0);
			}
		}
	}

	/** Mushroom feast: the owner's pets around eat a little. */
	private static void mushroomFeast(ServerLevel level, Mob mooshroom) {
		UUID owner = Pets.teamOf(mooshroom);
		if (owner == null) {
			return;
		}
		boolean fed = false;
		for (Mob mob : level.getEntitiesOfClass(Mob.class, mooshroom.getBoundingBox().inflate(aura(mooshroom) / 2.0),
				mob -> mob.isAlive() && Pets.isPet(mob) && !PetMinions.isMinion(mob) && owner.equals(Pets.teamOf(mob)))) {
			if (Pets.getHunger(mob) < PetData.MAX_HUNGER) {
				Pets.setHunger(mob, Math.min(PetData.MAX_HUNGER, Pets.getHunger(mob) + 1.0F));
				fed = true;
			}
		}
		if (fed) {
			level.sendParticles(ParticleTypes.MYCELIUM, mooshroom.getX(), mooshroom.getY(0.5), mooshroom.getZ(), 20, 1.5, 0.3, 1.5, 0.0);
			level.playSound(null, mooshroom.blockPosition(), SoundEvents.MOOSHROOM_EAT, SoundSource.NEUTRAL, 0.6F, 1.0F);
		}
	}

	/** Lookout: monsters around the owner glow, and the parrot calls out. */
	private static void lookout(ServerLevel level, Mob parrot) {
		ServerPlayer owner = ownerNear(parrot, 32.0);
		if (owner == null) {
			return;
		}
		boolean spotted = false;
		for (Mob mob : level.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(aura(parrot) + 8.0),
				mob -> mob instanceof Enemy && mob.isAlive() && !Pets.isPet(mob))) {
			if (!mob.hasEffect(MobEffects.GLOWING)) {
				spotted = true;
			}
			mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));
		}
		if (spotted) {
			level.playSound(null, parrot.blockPosition(), SoundEvents.PARROT_AMBIENT, SoundSource.NEUTRAL, 1.0F, 1.4F);
		}
	}

	// ---------------------------------------------------------------- damage

	/** Ancient bulk: the sniffer takes less damage. Called from {@code PetAbilities.modifyDamage}. */
	public static float modifyDamage(LivingEntity victim, ServerLevel level, DamageSource source, float damage) {
		Mob defender = pet(victim);
		if (defender != null && has(defender, PetStat.ANCIENT_BULK) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			damage *= 1.0F - ANCIENT_BULK_GUARD;
		}
		return damage;
	}

	/** Evasive flight: a parrot in the air dodges many attacks. */
	private static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
		Mob parrot = pet(victim);
		if (parrot instanceof Parrot && !parrot.onGround() && has(parrot, PetStat.EVASIVE_FLIGHT) && source.getEntity() != null
				&& !Pets.sameTeam(parrot, source.getEntity()) && parrot.getRandom().nextFloat() < EVASIVE_FLIGHT_CHANCE) {
			if (parrot.level() instanceof ServerLevel level) {
				level.sendParticles(ParticleTypes.CLOUD, parrot.getX(), parrot.getY(0.5), parrot.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
			}
			return false;
		}
		return true;
	}

	private static void afterDamage(LivingEntity victim, DamageSource source, float damageTaken) {
		if (!(victim.level() instanceof ServerLevel level) || damageTaken <= 0.0F) {
			return;
		}
		Entity sourceEntity = source.getEntity();
		LivingEntity attacker = sourceEntity instanceof LivingEntity living && living != victim && !Pets.sameTeam(victim, living) ? living : null;

		if (victim instanceof ServerPlayer owner && owner.isAlive() && owner.getHealth() < owner.getMaxHealth() * SHELL_GUARD_HEALTH) {
			shellGuard(level, owner);
		}
		Mob pet = pet(victim);
		if (pet == null || attacker == null) {
			return;
		}
		if (has(pet, PetStat.SPIKED_SHELL) && source.getDirectEntity() == attacker && !source.is(DamageTypes.THORNS)) {
			float damage = SPIKED_SHELL_DAMAGE * (pet instanceof Armadillo armadillo && armadillo.isScared() ? 2.0F : 1.0F);
			attacker.hurtServer(level, level.damageSources().thorns(pet), damage);
			attacker.knockback(0.6, pet.getX() - attacker.getX(), pet.getZ() - attacker.getZ(), source, 0.0F);
		}
		if (use(pet, PetStat.SPORE_CLOUD, SPORE_CLOUD_COOLDOWN)) {
			for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, pet.getBoundingBox().inflate(4.0),
					entity -> entity.isAlive() && !Pets.sameTeam(pet, entity) && !(entity instanceof Player))) {
				effect(near, MobEffects.NAUSEA, 100, 0);
				effect(near, MobEffects.POISON, 60, 0);
			}
			level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, pet.getX(), pet.getY(0.5), pet.getZ(), 60, 2.0, 1.0, 2.0, 0.0);
			level.sendParticles(ParticleTypes.MYCELIUM, pet.getX(), pet.getY(0.5), pet.getZ(), 40, 2.0, 1.0, 2.0, 0.0);
		}
	}

	/** Shell guard: the owner at low health gets a shell (Resistance II and Absorption) from an armadillo around. */
	private static void shellGuard(ServerLevel level, ServerPlayer owner) {
		for (Mob armadillo : level.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(AURA + 12.0),
				mob -> pet(mob) != null && owner.getUUID().equals(Pets.teamOf(mob)) && has(mob, PetStat.SHELL_GUARD)
						&& mob.distanceToSqr(owner) <= aura(mob) * aura(mob))) {
			if (use(armadillo, PetStat.SHELL_GUARD, SHELL_GUARD_COOLDOWN)) {
				effect(owner, MobEffects.RESISTANCE, duration(armadillo, 100), 1);
				effect(owner, MobEffects.ABSORPTION, duration(armadillo, 200), 0);
				level.sendParticles(ParticleTypes.WAX_ON, owner.getX(), owner.getY(0.5), owner.getZ(), 20, 0.4, 0.6, 0.4, 0.0);
				level.playSound(null, owner.blockPosition(), SoundEvents.ARMADILLO_ROLL, SoundSource.PLAYERS, 1.0F, 1.0F);
				return;
			}
		}
	}

	/** Nine lives: a cat that would go down lands on its feet instead, once every 5 minutes. */
	private static boolean allowDeath(LivingEntity entity, DamageSource source, float amount) {
		Mob cat = pet(entity);
		if (!(cat instanceof Cat) || PetMinions.isMinion(cat) || source.is(DamageTypes.GENERIC_KILL)
				|| source.is(DamageTypes.FELL_OUT_OF_WORLD) || !use(cat, PetStat.NINE_LIVES, NINE_LIVES_COOLDOWN)) {
			return true;
		}
		cat.setHealth(cat.getMaxHealth() * 0.5F);
		effect(cat, MobEffects.RESISTANCE, 60, 1);
		effect(cat, MobEffects.SPEED, 100, 1);
		if (cat.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, cat.getX(), cat.getY(0.5), cat.getZ(), 20, 0.3, 0.3, 0.3, 0.2);
			level.playSound(null, cat.blockPosition(), SoundEvents.CAT_PURREOW_BABY.value(), SoundSource.NEUTRAL, 1.0F, 1.0F);
		}
		return false;
	}
}
