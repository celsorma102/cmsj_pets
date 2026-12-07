package com.cmsj.pet.kind;

import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.Pets;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.level.PetProfiles;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ClearAllStatusEffectsConsumeEffect;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sustenance (passive) pets: they never attack. They produce items while fed, support the owner and the owner's pets,
 * and get experience from what they produce and from the fights they support. Monsters hunt them; when one is hit,
 * the owner's combat pets nearby rush to it.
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

	public static final int ENCHANTED_MILK_COOLDOWN = 6000;
	public static final int SANCTUARY_INTERVAL = 40;
	public static final int OUT_OF_COMBAT_TICKS = 100;
	public static final double HERD_RANGE = 12.0;
	public static final int PHOENIX_DELAY = 200;
	public static final int PHOENIX_COOLDOWN = 12000;
	public static final int WOOL_MANTLE_COOLDOWN = 600;
	public static final int WOOL_CLOUD_COOLDOWN = 300;
	public static final int STEED_GUARD_COOLDOWN = 400;
	public static final int FULL_BELLY_MIN_FOOD = 3;
	public static final int FULL_BELLY_INTERVAL = 600;
	public static final float LUCKY_LOOT_CHANCE = 0.25F;
	public static final int BLINK_COOLDOWN = 400;
	public static final int WAR_HORN_COOLDOWN = 2400;
	public static final double WAR_HORN_RANGE = 24.0;
	public static final int BURROW_SIZE = 27;

	/** Pet -> production progress in ticks. */
	private static final Map<UUID, Integer> PROGRESS = new HashMap<>();
	private static final Map<UUID, Map<PetStat, Long>> COOLDOWNS = new HashMap<>();
	/** Owner -> game time of the last damage they took. */
	private static final Map<UUID, Long> OWNER_HURT = new HashMap<>();
	/** Owner -> game time when the wool mantle is charged again. */
	private static final Map<UUID, Long> MANTLE = new HashMap<>();

	private PetPassives() {
	}

	public static void init() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(PetPassives::allowDamage);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> afterDamage(entity, source, damageTaken));
		ServerLivingEntityEvents.AFTER_DEATH.register(PetPassives::afterDeath);
	}

	// ---------------------------------------------------------------- helpers

	public static boolean isPassivePet(@Nullable Entity entity) {
		return entity instanceof Mob mob && Pets.isPet(mob) && PetCategory.isPassive(mob) && !PetDowned.isDowned(mob);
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

	/** Base aura range plus the pet's {@link PetStat#AURA_RANGE}. */
	private static double aura(Mob pet, double base) {
		return base + PetSkills.stat(pet, PetStat.AURA_RANGE);
	}

	private static int duration(Mob pet, int ticks) {
		return Math.round(ticks * (1.0F + PetSkills.stat(pet, PetStat.BUFF_DURATION)));
	}

	/** The owner's standing pets of one category around {@code center}. */
	private static List<Mob> team(ServerLevel level, UUID owner, Entity center, double range, @Nullable PetCategory category) {
		return level.getEntitiesOfClass(Mob.class, center.getBoundingBox().inflate(range), mob -> mob.isAlive() && Pets.isPet(mob)
				&& owner.equals(Pets.teamOf(mob)) && !PetDowned.isDowned(mob) && (category == null || PetCategory.of(mob) == category));
	}

	/** The owner's passive pets with {@code stat} within their aura range of {@code target}. */
	private static List<Mob> auras(ServerLevel level, UUID owner, Entity target, PetStat stat, double base) {
		List<Mob> found = new ArrayList<>();
		for (Mob pet : team(level, owner, target, base + 12.0, PetCategory.SUSTENANCE)) {
			if (has(pet, stat) && pet.distanceToSqr(target) <= aura(pet, base) * aura(pet, base)) {
				found.add(pet);
			}
		}
		return found;
	}

	private static void effect(LivingEntity entity, Holder<MobEffect> effect, int ticks, int amplifier) {
		entity.addEffect(new MobEffectInstance(effect, ticks, amplifier, false, true));
	}

	// ---------------------------------------------------------------- production

	/** Ticks between productions for this pet. */
	public static int produceTicks(Mob pet) {
		return Math.round(PRODUCE_TICKS * com.cmsj.pet.PetConfig.get().productionMultiplier() * (1.0F - Math.min(0.6F, PetSkills.stat(pet, PetStat.PRODUCE_RATE))));
	}

	private static void produceTick(ServerLevel level, Mob pet, UUID owner, int step) {
		if (Pets.getHunger(pet) < MIN_HUNGER) {
			return;
		}
		// A shepherd goat nearby doubles the pace of the other passive pets.
		boolean herded = false;
		for (Mob goat : auras(level, owner, pet, PetStat.SHEPHERD, SUPPORT_RANGE)) {
			if (goat != pet) {
				herded = true;
				break;
			}
		}
		int progress = PROGRESS.merge(pet.getUUID(), herded ? step * 2 : step, Integer::sum);
		if (progress >= produceTicks(pet)) {
			PROGRESS.put(pet.getUUID(), 0);
			produce(level, pet);
		}
	}

	/** Produces once now: the mob's items, its unique extras, experience and the hunger it costs. */
	public static List<ItemStack> produce(ServerLevel level, Mob pet) {
		List<ItemStack> items = new ArrayList<>();
		float yield = PetSkills.stat(pet, PetStat.YIELD);
		int count = 1 + (int) yield + (pet.getRandom().nextFloat() < yield - (int) yield ? 1 : 0);
		for (int i = 0; i < count; i++) {
			items.add(common(pet));
		}
		if (pet.getRandom().nextFloat() < BASE_RARE_CHANCE + PetSkills.stat(pet, PetStat.QUALITY)) {
			items.add(rare(pet));
		}
		if (has(pet, PetStat.GOLDEN_EGG)) {
			float roll = pet.getRandom().nextFloat();
			items.add(roll < 0.15F ? new ItemStack(Items.GOLD_INGOT) : new ItemStack(Items.GOLD_NUGGET, 2 + pet.getRandom().nextInt(3)));
		}
		if (has(pet, PetStat.TRUFFLE)) {
			items.add(truffle(level, pet));
		}
		if (pet instanceof Sheep sheep && has(pet, PetStat.ENDLESS_WOOL) && pet.getRandom().nextFloat() < 0.25F) {
			items.add(new ItemStack(Items.CARPET.pick(sheep.getColor()), 2));
		}
		PetCompanions.extras(level, pet, items);
		Pets.setHunger(pet, Pets.getHunger(pet) - PRODUCE_HUNGER);
		PetLevels.addXp(pet, PRODUCE_XP);
		deliver(level, pet, items);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pet.getX(), pet.getY(0.8), pet.getZ(), 6, 0.3, 0.3, 0.3, 0.0);
		level.playSound(null, pet.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.5F, 1.4F);
		return items;
	}

	private static ItemStack common(Mob pet) {
		return switch (pet) {
			case Cow ignored -> new ItemStack(Items.LEATHER);
			case Chicken ignored -> new ItemStack(Items.EGG);
			case Sheep sheep -> new ItemStack(Items.WOOL.pick(sheep.getColor()));
			case Pig ignored -> new ItemStack(List.of(Items.CARROT, Items.POTATO, Items.BROWN_MUSHROOM, Items.RED_MUSHROOM)
					.get(pet.getRandom().nextInt(4)));
			case Rabbit ignored -> new ItemStack(Items.RABBIT_HIDE);
			case Goat ignored -> new ItemStack(Items.RAW_COPPER);
			case net.minecraft.world.entity.animal.sniffer.Sniffer ignored ->
					new ItemStack(pet.getRandom().nextBoolean() ? Items.TORCHFLOWER_SEEDS : Items.PITCHER_POD);
			case net.minecraft.world.entity.animal.feline.Cat ignored -> new ItemStack(Items.STRING);
			case net.minecraft.world.entity.animal.axolotl.Axolotl ignored -> new ItemStack(Items.CLAY_BALL, 2);
			case net.minecraft.world.entity.animal.armadillo.Armadillo ignored -> new ItemStack(Items.ARMADILLO_SCUTE);
			case net.minecraft.world.entity.animal.cow.MushroomCow mooshroom ->
					new ItemStack(mooshroom.getVariant() == net.minecraft.world.entity.animal.cow.MushroomCow.Variant.BROWN
							? Items.BROWN_MUSHROOM : Items.RED_MUSHROOM, 2);
			case net.minecraft.world.entity.animal.parrot.Parrot ignored -> new ItemStack(Items.FEATHER, 2);
			default -> new ItemStack(Items.WHEAT_SEEDS);
		};
	}

	private static ItemStack rare(Mob pet) {
		return switch (pet) {
			case Cow ignored -> new ItemStack(Items.MILK_BUCKET);
			case Chicken ignored -> new ItemStack(Items.GOLD_NUGGET, 3);
			case Sheep sheep -> new ItemStack(Items.BED.pick(sheep.getColor()));
			case Pig ignored -> new ItemStack(Items.EMERALD);
			case Rabbit ignored -> new ItemStack(Items.RABBIT_FOOT);
			case Goat ignored -> new ItemStack(Items.RAW_IRON);
			case net.minecraft.world.entity.animal.sniffer.Sniffer ignored -> new ItemStack(Items.SNIFFER_EGG);
			case net.minecraft.world.entity.animal.feline.Cat ignored -> new ItemStack(Items.PHANTOM_MEMBRANE);
			case net.minecraft.world.entity.animal.axolotl.Axolotl ignored -> new ItemStack(Items.GLOW_BERRIES, 3);
			case net.minecraft.world.entity.animal.armadillo.Armadillo ignored -> new ItemStack(Items.ARMADILLO_SCUTE, 3);
			case net.minecraft.world.entity.animal.cow.MushroomCow ignored -> new ItemStack(Items.MUSHROOM_STEW);
			case net.minecraft.world.entity.animal.parrot.Parrot ignored -> new ItemStack(Items.MUSIC_DISC_CAT);
			default -> new ItemStack(Items.WHEAT);
		};
	}

	/** Truffle hunt: what the pig digs up depends on where it is. */
	private static ItemStack truffle(ServerLevel level, Mob pig) {
		float roll = pig.getRandom().nextFloat();
		if (level.dimension() == Level.NETHER) {
			return roll < 0.03F ? new ItemStack(Items.ANCIENT_DEBRIS) : roll < 0.4F ? new ItemStack(Items.GOLD_NUGGET, 3) : new ItemStack(Items.QUARTZ, 2);
		}
		if (pig.getY() < 0.0) {
			return roll < 0.04F ? new ItemStack(Items.DIAMOND) : roll < 0.3F ? new ItemStack(Items.RAW_GOLD) : new ItemStack(Items.RAW_IRON);
		}
		return roll < 0.08F ? new ItemStack(Items.EMERALD) : roll < 0.4F ? new ItemStack(Items.GOLDEN_CARROT) : new ItemStack(Items.BROWN_MUSHROOM, 2);
	}

	/** The cow's enchanted milk: clears bad effects, then gives Regeneration II and Absorption II. */
	public static ItemStack enchantedMilk(Mob cow) {
		ItemStack milk = new ItemStack(Items.MILK_BUCKET);
		Consumable consumable = Consumables.defaultDrink()
				.onConsume(ClearAllStatusEffectsConsumeEffect.INSTANCE)
				.onConsume(new ApplyStatusEffectsConsumeEffect(List.of(
						new MobEffectInstance(MobEffects.REGENERATION, duration(cow, 200), 1),
						new MobEffectInstance(MobEffects.ABSORPTION, duration(cow, 2400), 1))))
				.build();
		milk.set(DataComponents.CONSUMABLE, consumable);
		milk.set(DataComponents.ITEM_NAME, Component.translatable("item.cmsj_pets.enchanted_milk"));
		milk.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return milk;
	}

	/** Barn: straight to the owner nearby; Burrow: into the rabbit's chest; otherwise on the ground. */
	private static void deliver(ServerLevel level, Mob pet, List<ItemStack> items) {
		ServerPlayer owner = has(pet, PetStat.BARN) ? ownerNear(pet, 32.0) : null;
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
				stack = storeInBurrow(pet, stack);
				if (stack.isEmpty()) {
					continue;
				}
			}
			pet.spawnAtLocation(level, stack);
		}
	}

	// ---------------------------------------------------------------- burrow

	/** The rabbit's chest, saved on the rabbit. */
	public static List<ItemStack> burrow(Mob rabbit) {
		List<ItemStack> saved = rabbit.getAttachedOrElse(PetAttachments.BURROW, List.of());
		List<ItemStack> items = new ArrayList<>(saved);
		while (items.size() < BURROW_SIZE) {
			items.add(ItemStack.EMPTY);
		}
		return items;
	}

	private static ItemStack storeInBurrow(Mob rabbit, ItemStack stack) {
		SimpleContainer container = new SimpleContainer(burrow(rabbit).toArray(ItemStack[]::new));
		ItemStack left = container.addItem(stack);
		saveBurrow(rabbit, container);
		return left;
	}

	private static void saveBurrow(Mob rabbit, Container container) {
		List<ItemStack> items = new ArrayList<>();
		for (int i = 0; i < container.getContainerSize(); i++) {
			items.add(container.getItem(i).copy());
		}
		rabbit.setAttached(PetAttachments.BURROW, items);
	}

	/** Opens the rabbit's burrow for its owner. */
	public static boolean openBurrow(ServerPlayer player, Mob rabbit) {
		if (!has(rabbit, PetStat.BURROW) || !Pets.isOwnedBy(rabbit, player)) {
			return false;
		}
		SimpleContainer container = new SimpleContainer(burrow(rabbit).toArray(ItemStack[]::new)) {
			@Override
			public void setChanged() {
				super.setChanged();
				saveBurrow(rabbit, this);
			}
		};
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory, container),
				Component.translatable("container.cmsj_pets.burrow", rabbit.getDisplayName())));
		return true;
	}

	// ---------------------------------------------------------------- tick

	/** Called every server tick for every standing passive pet. */
	public static void tick(Mob pet) {
		if (!(pet.level() instanceof ServerLevel level) || !pet.isAlive()) {
			return;
		}
		PetData data = Pets.get(pet);
		if (data == null) {
			return;
		}
		int time = pet.tickCount + pet.getId();
		if (time % 20 == 0) {
			produceTick(level, pet, data.owner(), 20);
		}
		if (has(pet, PetStat.ENCHANTED_MILK) && ready(pet, PetStat.ENCHANTED_MILK) && Pets.getHunger(pet) >= MIN_HUNGER) {
			cooldown(pet, PetStat.ENCHANTED_MILK, ENCHANTED_MILK_COOLDOWN);
			deliver(level, pet, List.of(enchantedMilk(pet)));
			level.playSound(null, pet.blockPosition(), SoundEvents.COW_MILK, SoundSource.NEUTRAL, 1.0F, 1.2F);
		}
		if (time % SANCTUARY_INTERVAL == 0 && has(pet, PetStat.SANCTUARY)) {
			sanctuary(level, pet, data.owner());
		}
		if (time % 5 == 0 && has(pet, PetStat.SKY_RIDE)) {
			ServerPlayer owner = ownerNear(pet, aura(pet, 16.0));
			if (owner != null && !owner.onGround() && owner.fallDistance > 3.0 && !owner.getAbilities().flying) {
				owner.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0, true, false));
			}
		}
		if (pet instanceof Sheep sheep && time % 20 == 0 && has(pet, PetStat.ENDLESS_WOOL) && sheep.isSheared()) {
			sheep.setSheared(false);
		}
		if (time % 20 == 0 && has(pet, PetStat.FULL_BELLY)) {
			ServerPlayer owner = ownerNear(pet, aura(pet, 16.0));
			if (owner != null) {
				if (owner.getFoodData().getFoodLevel() < FULL_BELLY_MIN_FOOD) {
					owner.getFoodData().setFoodLevel(FULL_BELLY_MIN_FOOD);
				}
				if (use(pet, PetStat.FULL_BELLY, FULL_BELLY_INTERVAL)) {
					owner.addEffect(new MobEffectInstance(MobEffects.SATURATION, 2, 0, true, false));
				}
			}
		}
		if (pet instanceof Pig && has(pet, PetStat.STEED) && pet.getFirstPassenger() instanceof Player rider && Pets.isOwnedBy(pet, rider)
				&& time % 20 == 0) {
			effect(pet, MobEffects.SPEED, 40, 1);
		}
		if (time % 40 == 0 && has(pet, PetStat.LUCKY_FOOT)) {
			ServerPlayer owner = ownerNear(pet, aura(pet, 16.0));
			if (owner != null) {
				owner.addEffect(new MobEffectInstance(MobEffects.LUCK, 60, 1, true, false));
				owner.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 60, 0, true, false));
			}
		}
		if (time % 20 == 0 && has(pet, PetStat.WAR_HORN) && ready(pet, PetStat.WAR_HORN)) {
			warHorn(level, pet, data.owner());
		}
	}

	/** Out of combat, the owner and the owner's pets around the cow heal. */
	private static void sanctuary(ServerLevel level, Mob cow, UUID owner) {
		long now = level.getGameTime();
		if (now - OWNER_HURT.getOrDefault(owner, Long.MIN_VALUE / 2) < OUT_OF_COMBAT_TICKS) {
			return;
		}
		double range = aura(cow, AURA_BASE);
		List<LivingEntity> healed = new ArrayList<>(team(level, owner, cow, range, null));
		ServerPlayer player = ownerNear(cow, range);
		if (player != null) {
			healed.add(player);
		}
		for (LivingEntity entity : healed) {
			if (entity.getHealth() < entity.getMaxHealth() && (!(entity instanceof Mob mob) || mob.getTarget() == null)) {
				entity.heal(1.0F);
				level.sendParticles(ParticleTypes.HEART, entity.getX(), entity.getY(1.0), entity.getZ(), 1, 0.2, 0.1, 0.2, 0.0);
			}
		}
	}

	/** When the owner's combat pets fight, the goat sounds its horn: Strength II and Resistance I for them. */
	private static void warHorn(ServerLevel level, Mob goat, UUID owner) {
		List<Mob> fighters = team(level, owner, goat, aura(goat, WAR_HORN_RANGE), PetCategory.COMBAT);
		if (fighters.stream().noneMatch(mob -> mob.getTarget() != null && mob.getTarget().isAlive())) {
			return;
		}
		cooldown(goat, PetStat.WAR_HORN, WAR_HORN_COOLDOWN);
		for (Mob fighter : fighters) {
			effect(fighter, MobEffects.STRENGTH, duration(goat, 200), 1);
			effect(fighter, MobEffects.RESISTANCE, duration(goat, 200), 0);
		}
		level.playSound(null, goat.blockPosition(), SoundEvents.GOAT_HORN_SOUND_VARIANTS.getFirst().value(), SoundSource.NEUTRAL, 4.0F, 1.0F);
	}

	// ---------------------------------------------------------------- damage

	/** Herd bond: half the damage the cow takes is shared by the owner's combat pets nearby. */
	public static float modifyDamage(LivingEntity victim, ServerLevel level, DamageSource source, float damage) {
		if (victim instanceof Mob cow && isPassivePet(cow) && has(cow, PetStat.HERD_BOND) && damage > 0.0F
				&& !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			UUID owner = Pets.teamOf(cow);
			List<Mob> herd = owner == null ? List.of() : team(level, owner, cow, HERD_RANGE, PetCategory.COMBAT);
			if (!herd.isEmpty()) {
				float shared = damage * 0.5F / herd.size();
				for (Mob mob : herd) {
					mob.hurtServer(level, level.damageSources().magic(), shared);
				}
				return damage * 0.5F;
			}
		}
		return damage;
	}

	private static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
		if (victim instanceof Mob goat && isPassivePet(goat) && has(goat, PetStat.MOUNTAIN_FEET) && source.is(DamageTypeTags.IS_FALL)) {
			return false;
		}
		if (!(victim instanceof ServerPlayer player) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || amount <= 0.0F) {
			return true;
		}
		ServerLevel level = player.level();
		long now = level.getGameTime();
		// Steed: the pig protects its rider from one hit every 20 s.
		if (player.getVehicle() instanceof Mob pig && isPassivePet(pig) && Pets.isOwnedBy(pig, player) && use(pig, PetStat.STEED, STEED_GUARD_COOLDOWN)) {
			level.sendParticles(ParticleTypes.CRIT, player.getX(), player.getY(0.5), player.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
			return false;
		}
		// Wool mantle: the next hit is absorbed whole, then it charges again for 30 s.
		if (now >= MANTLE.getOrDefault(player.getUUID(), 0L) && !auras(level, player.getUUID(), player, PetStat.WOOL_MANTLE, 16.0).isEmpty()) {
			MANTLE.put(player.getUUID(), now + WOOL_MANTLE_COOLDOWN);
			level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(0.5), player.getZ(), 15, 0.4, 0.5, 0.4, 0.02);
			level.playSound(null, player.blockPosition(), SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 1.0F, 1.0F);
			return false;
		}
		return true;
	}

	public static boolean mantleReady(ServerPlayer player) {
		return player.level().getGameTime() >= MANTLE.getOrDefault(player.getUUID(), 0L);
	}

	private static void afterDamage(LivingEntity victim, DamageSource source, float damageTaken) {
		if (!(victim.level() instanceof ServerLevel level) || damageTaken <= 0.0F) {
			return;
		}
		if (victim instanceof ServerPlayer player) {
			OWNER_HURT.put(player.getUUID(), level.getGameTime());
		}
		if (!(victim instanceof Mob pet) || !isPassivePet(pet) || !pet.isAlive()) {
			return;
		}
		Entity sourceEntity = source.getEntity();
		LivingEntity attacker = sourceEntity instanceof LivingEntity living && living != pet && !Pets.sameTeam(pet, living) ? living : null;
		UUID owner = Pets.teamOf(pet);

		float flee = PetSkills.stat(pet, PetStat.FLEE);
		if (flee > 0.0F) {
			effect(pet, MobEffects.SPEED, Math.round(flee * 20.0F), 1);
		}
		if (attacker == null || owner == null) {
			return;
		}
		protect(level, pet, owner, attacker);
		if (has(pet, PetStat.ALARM)) {
			attacker.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0, false, false));
		}
		if (use(pet, PetStat.WOOL_CLOUD, WOOL_CLOUD_COOLDOWN)) {
			for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, pet.getBoundingBox().inflate(4.0),
					entity -> entity.isAlive() && !Pets.sameTeam(pet, entity) && !(entity instanceof Player))) {
				effect(near, MobEffects.BLINDNESS, 60, 0);
				effect(near, MobEffects.SLOWNESS, 60, 1);
				if (near instanceof Mob mob && mob.getTarget() == pet) {
					mob.setTarget(null);
				}
			}
			effect(pet, MobEffects.INVISIBILITY, duration(pet, 80), 0);
			level.sendParticles(ParticleTypes.CLOUD, pet.getX(), pet.getY(0.5), pet.getZ(), 40, 1.5, 0.8, 1.5, 0.02);
			level.playSound(null, pet.blockPosition(), SoundEvents.WOOL_BREAK, SoundSource.NEUTRAL, 1.0F, 0.8F);
		}
		if (use(pet, PetStat.BLINK, BLINK_COOLDOWN)) {
			ServerPlayer player = ownerNear(pet, 64.0);
			if (player != null) {
				pet.teleportTo(player.getX() + 1.0, player.getY(), player.getZ() + 1.0);
				pet.getNavigation().stop();
				effect(pet, MobEffects.INVISIBILITY, duration(pet, 60), 0);
				level.sendParticles(ParticleTypes.PORTAL, pet.getX(), pet.getY(0.5), pet.getZ(), 20, 0.3, 0.3, 0.3, 0.1);
				level.playSound(null, pet.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 0.6F, 1.6F);
			}
		}
		if (has(pet, PetStat.MOUNTAIN_FEET) && source.getDirectEntity() == attacker) {
			attacker.knockback(1.0, pet.getX() - attacker.getX(), pet.getZ() - attacker.getZ(), source, 0.0F);
			level.playSound(null, pet.blockPosition(), SoundEvents.GOAT_RAM_IMPACT, SoundSource.NEUTRAL, 1.0F, 1.0F);
		}
	}

	/** A passive pet is hit: the owner's combat pets nearby get Speed II and go for the attacker. */
	private static void protect(ServerLevel level, Mob pet, UUID owner, LivingEntity attacker) {
		for (Mob guard : team(level, owner, pet, PROTECT_RANGE, PetCategory.COMBAT)) {
			effect(guard, MobEffects.SPEED, PROTECT_SPEED_TICKS, 1);
			if (Pets.mayFight(guard) && attacker.isAlive()) {
				guard.setTarget(attacker);
			}
		}
	}

	// ---------------------------------------------------------------- downed

	/**
	 * Phoenix: a downed chicken gets up on its own after 10 s, once every 10 min.
	 *
	 * @return true if it got up
	 */
	public static boolean tryPhoenix(Mob pet, int ticksLeft) {
		if (PetDowned.downedTicks() - ticksLeft >= PHOENIX_DELAY && use(pet, PetStat.PHOENIX, PHOENIX_COOLDOWN)) {
			PetDowned.revive(pet);
			if (pet.level() instanceof ServerLevel level) {
				level.sendParticles(ParticleTypes.FLAME, pet.getX(), pet.getY(0.5), pet.getZ(), 30, 0.4, 0.5, 0.4, 0.05);
			}
			return true;
		}
		return false;
	}

	// ---------------------------------------------------------------- experience and loot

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

	/** Rabbit's foot: kills by the owner's pets near a lucky rabbit may drop their loot twice. */
	public static boolean luckyLoot(DamageSource source, LivingEntity victim) {
		Entity killer = source.getEntity();
		UUID owner = killer instanceof Mob mob && Pets.isPet(mob) ? Pets.teamOf(mob) : null;
		if (owner == null || !(victim.level() instanceof ServerLevel level) || owner.equals(Pets.teamOf(victim))) {
			return false;
		}
		return !auras(level, owner, victim, PetStat.LUCKY_FOOT, 24.0).isEmpty() && victim.getRandom().nextFloat() < LUCKY_LOOT_CHANCE;
	}

	/** Production progress of a pet, in ticks. */
	public static int progress(Mob pet) {
		return PROGRESS.getOrDefault(pet.getUUID(), 0);
	}

	/** Test helper: clears the production progress and cooldowns of a pet. */
	public static void resetTimers(Mob pet) {
		PROGRESS.remove(pet.getUUID());
		COOLDOWNS.remove(pet.getUUID());
	}

	public static void resetMantle(Player player) {
		MANTLE.remove(player.getUUID());
	}

	/** Items a production would give (without the side effects), for tests. */
	public static Item commonItem(Mob pet) {
		return common(pet).getItem();
	}
}
