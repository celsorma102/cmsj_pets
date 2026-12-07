package com.cmsj.pet.kind;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Mounts: they never pick fights. They carry their owner (and friends), keep the owner's things in saddlebags and
 * look after their riders. Only one is out at a time.
 */
public final class PetMounts {
	/** Saddlebag rows from Deep Bags, on top of the Saddlebags skill. */
	public static final int DEEP_BAGS_ROWS = 3;
	public static final int MAX_BAG_ROWS = 6;
	public static final int COLLECT_INTERVAL = 10;
	public static final int NIGHT_EYES_TICKS = 300;
	public static final int SPUR_COOLDOWN = 200;
	public static final double CARAVAN_RANGE = 16.0;
	public static final float STUBBORN_KICK_DAMAGE = 4.0F;
	public static final int STUBBORN_KICK_COOLDOWN = 20;
	public static final double SPIT_GUARD_RANGE = 10.0;
	public static final int SPIT_GUARD_COOLDOWN = 40;
	public static final float THICK_WOOL_GUARD = 0.5F;
	public static final double SANDSTORM_RANGE = 6.0;
	public static final int SANDSTORM_COOLDOWN = 200;
	public static final double TAILWIND_BONUS = 0.6;
	public static final int CLOUD_DOCK_TICKS = 200;
	public static final int GHAST_GUARD_COOLDOWN = 60;

	private static final Identifier TAILWIND_ID = Cmsj_pets.id("tailwind");
	private static final Map<UUID, Map<PetStat, Long>> COOLDOWNS = new HashMap<>();
	/** Mount -> players riding it last tick (Cloud Dock). */
	private static final Map<UUID, List<Player>> RIDERS = new HashMap<>();

	private PetMounts() {
	}

	public static void init() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> afterDamage(entity, source));
	}

	// ---------------------------------------------------------------- helpers

	public static boolean isMountPet(@Nullable Entity entity) {
		return entity instanceof Mob mob && Pets.isPet(mob) && PetCategory.isMount(mob) && !PetDowned.isDowned(mob);
	}

	private static boolean has(Mob pet, PetStat stat) {
		return PetSkills.stat(pet, stat) > 0.0F;
	}

	public static boolean ready(Mob pet, PetStat stat) {
		Long readyAt = COOLDOWNS.getOrDefault(pet.getUUID(), Map.of()).get(stat);
		return readyAt == null || pet.level().getGameTime() >= readyAt;
	}

	private static boolean use(Mob pet, PetStat stat, int cooldown) {
		if (has(pet, stat) && ready(pet, stat)) {
			COOLDOWNS.computeIfAbsent(pet.getUUID(), id -> new EnumMap<>(PetStat.class)).put(stat, pet.level().getGameTime() + com.cmsj.pet.PetConfig.cooldown(cooldown));
			return true;
		}
		return false;
	}

	public static void resetCooldowns(Mob pet) {
		COOLDOWNS.remove(pet.getUUID());
	}

	/** The owner, if riding the mount. */
	public static @Nullable ServerPlayer ownerRiding(Mob mount) {
		for (Entity passenger : mount.getPassengers()) {
			if (passenger instanceof ServerPlayer player && Pets.isOwnedBy(mount, player)) {
				return player;
			}
		}
		return null;
	}

	/** The mount pet the player rides, if it is theirs. */
	private static @Nullable Mob mountOf(Player player) {
		return player.getVehicle() instanceof Mob mount && isMountPet(mount) && Pets.isOwnedBy(mount, player) ? mount : null;
	}

	private static void effect(LivingEntity entity, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect, int ticks, int amplifier) {
		entity.addEffect(new MobEffectInstance(effect, ticks, amplifier, false, true));
	}

	// ---------------------------------------------------------------- saddlebags

	/** Rows of 9 slots of the mount's saddlebags: 0 without the skill. */
	public static int bagRows(Mob mount) {
		int rows = Math.round(PetSkills.stat(mount, PetStat.SADDLEBAGS));
		if (rows > 0 && has(mount, PetStat.DEEP_BAGS)) {
			rows += DEEP_BAGS_ROWS;
		}
		return Math.min(MAX_BAG_ROWS, rows);
	}

	public static List<ItemStack> bags(Mob mount) {
		return mount.getAttachedOrElse(PetAttachments.SADDLEBAGS, List.of());
	}

	/** The saddlebags as a container of the current size. Items over the size (after a skill reset) fall to the ground. */
	private static SimpleContainer container(Mob mount) {
		int size = bagRows(mount) * 9;
		List<ItemStack> items = bags(mount);
		SimpleContainer container = new SimpleContainer(size) {
			@Override
			public void setChanged() {
				super.setChanged();
				save(mount, this);
			}
		};
		for (int i = 0; i < items.size(); i++) {
			ItemStack stack = items.get(i).copy();
			if (i < size) {
				container.setItem(i, stack);
			} else if (!stack.isEmpty() && mount.level() instanceof ServerLevel level) {
				mount.spawnAtLocation(level, stack);
			}
		}
		if (items.size() > size) {
			save(mount, container);
		}
		return container;
	}

	private static void save(Mob mount, SimpleContainer container) {
		List<ItemStack> items = new ArrayList<>();
		for (int i = 0; i < container.getContainerSize(); i++) {
			items.add(container.getItem(i).copy());
		}
		mount.setAttached(PetAttachments.SADDLEBAGS, items);
	}

	/** Puts a stack in the saddlebags; returns what did not fit. */
	public static ItemStack stash(Mob mount, ItemStack stack) {
		if (bagRows(mount) <= 0) {
			return stack;
		}
		SimpleContainer container = container(mount);
		ItemStack left = container.addItem(stack.copy());
		save(mount, container);
		return left;
	}

	/** Opens the saddlebags for the owner. Returns false (with a message) without the skill. */
	public static boolean openBags(ServerPlayer player, Mob mount) {
		if (!Pets.isOwnedBy(mount, player)) {
			return false;
		}
		int rows = bagRows(mount);
		if (rows <= 0) {
			player.sendOverlayMessage(Component.translatable("message.cmsj_pets.saddlebags.none"));
			return false;
		}
		SimpleContainer container = container(mount);
		MenuType<ChestMenu> type = switch (rows) {
			case 1 -> MenuType.GENERIC_9x1;
			case 2 -> MenuType.GENERIC_9x2;
			case 3 -> MenuType.GENERIC_9x3;
			case 4 -> MenuType.GENERIC_9x4;
			case 5 -> MenuType.GENERIC_9x5;
			default -> MenuType.GENERIC_9x6;
		};
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ChestMenu(type, id, inventory, container, rows),
				Component.translatable("container.cmsj_pets.saddlebags", mount.getDisplayName())));
		return true;
	}

	/** Collector: items around the ridden mount go to the saddlebags, or to the rider when they are full or missing. */
	private static void collect(ServerLevel level, Mob mount, ServerPlayer owner) {
		double range = PetSkills.stat(mount, PetStat.COLLECT);
		if (range <= 0.0) {
			return;
		}
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, mount.getBoundingBox().inflate(range),
				item -> item.isAlive() && !item.hasPickUpDelay())) {
			ItemStack before = item.getItem();
			ItemStack left = stash(mount, before);
			if (left.getCount() != before.getCount()) {
				level.playSound(null, mount.blockPosition(), SoundEvents.BUNDLE_INSERT, SoundSource.NEUTRAL, 0.3F, 1.2F);
			}
			if (left.isEmpty()) {
				item.discard();
			} else {
				item.setItem(left);
				PetKinds.giveTo(owner, item);
			}
		}
	}

	// ---------------------------------------------------------------- tick

	/** Called every server tick for every standing mount pet. */
	public static void tick(Mob mount) {
		if (!(mount.level() instanceof ServerLevel level) || !mount.isAlive()) {
			return;
		}
		int time = mount.tickCount + mount.getId();
		ServerPlayer owner = ownerRiding(mount);

		if (mount instanceof Llama llama) {
			trek(llama);
		}
		tailwind(mount, owner != null && has(mount, PetStat.TAILWIND));
		cloudDock(mount);

		if (owner != null) {
			if (time % COLLECT_INTERVAL == 0) {
				collect(level, mount, owner);
			}
			if (time % 100 == 0 && has(mount, PetStat.NIGHT_EYES)) {
				effect(owner, MobEffects.NIGHT_VISION, NIGHT_EYES_TICKS, 0);
			}
			if (time % 40 == 0 && has(mount, PetStat.CARAVAN)) {
				for (Mob pet : level.getEntitiesOfClass(Mob.class, mount.getBoundingBox().inflate(CARAVAN_RANGE),
						pet -> pet != mount && Pets.isPet(pet) && Pets.isOwnedBy(pet, owner) && !PetDowned.isDowned(pet))) {
					effect(pet, MobEffects.SPEED, 60, 0);
				}
				effect(mount, MobEffects.SPEED, 60, 0);
			}
			if (time % 40 == 0 && has(mount, PetStat.OASIS)) {
				for (Entity passenger : mount.getPassengers()) {
					if (passenger instanceof LivingEntity rider) {
						effect(rider, MobEffects.REGENERATION, 60, 0);
					}
				}
			}
			if (time % 10 == 0 && has(mount, PetStat.DUNE_RUNNER)) {
				var ground = mount.getBlockStateOn();
				if (ground.is(BlockTags.SAND) || ground.is(BlockTags.TERRACOTTA) || ground.is(BlockTags.BADLANDS_TERRACOTTA)) {
					effect(mount, MobEffects.SPEED, 20, 1);
				}
			}
		}
		if (time % 20 == 0 && mount instanceof Llama llama) {
			spitGuard(level, llama);
		}
	}

	/** Trek: the llama wears a hidden saddle, so its owner can steer it. */
	private static void trek(Llama llama) {
		boolean trek = has(llama, PetStat.TREK);
		ItemStack saddle = llama.getItemBySlot(EquipmentSlot.SADDLE);
		if (trek && saddle.isEmpty()) {
			// Vanilla saddles only fit horses, camels, pigs and striders: this one fits any mob.
			ItemStack hidden = new ItemStack(Items.SADDLE);
			hidden.set(net.minecraft.core.component.DataComponents.EQUIPPABLE,
					net.minecraft.world.item.equipment.Equippable.builder(EquipmentSlot.SADDLE).build());
			llama.setItemSlot(EquipmentSlot.SADDLE, hidden);
			llama.setDropChance(EquipmentSlot.SADDLE, 0.0F);
		} else if (!trek && !saddle.isEmpty()) {
			llama.setItemSlot(EquipmentSlot.SADDLE, ItemStack.EMPTY);
		}
	}

	/** Tailwind: much faster flight while the owner rides. */
	private static void tailwind(Mob mount, boolean on) {
		AttributeInstance flying = mount.getAttribute(Attributes.FLYING_SPEED);
		if (flying == null) {
			return;
		}
		if (on && !flying.hasModifier(TAILWIND_ID)) {
			flying.addTransientModifier(new AttributeModifier(TAILWIND_ID, TAILWIND_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		} else if (!on && flying.hasModifier(TAILWIND_ID)) {
			flying.removeModifier(TAILWIND_ID);
		}
	}

	/** Cloud Dock: whoever gets off the ghast floats down. */
	private static void cloudDock(Mob mount) {
		if (!has(mount, PetStat.CLOUD_DOCK)) {
			RIDERS.remove(mount.getUUID());
			return;
		}
		List<Player> now = new ArrayList<>();
		for (Entity passenger : mount.getPassengers()) {
			if (passenger instanceof Player player) {
				now.add(player);
			}
		}
		for (Player before : RIDERS.getOrDefault(mount.getUUID(), List.of())) {
			if (!now.contains(before) && before.isAlive()) {
				effect(before, MobEffects.SLOW_FALLING, CLOUD_DOCK_TICKS, 0);
			}
		}
		if (now.isEmpty()) {
			RIDERS.remove(mount.getUUID());
		} else {
			RIDERS.put(mount.getUUID(), now);
		}
	}

	/** Spit Guard: the llama spits at monsters that go for it or its owner. */
	private static void spitGuard(ServerLevel level, Llama llama) {
		if (!has(llama, PetStat.SPIT_GUARD) || !ready(llama, PetStat.SPIT_GUARD)) {
			return;
		}
		PetData data = Pets.get(llama);
		if (data == null) {
			return;
		}
		for (Mob enemy : level.getEntitiesOfClass(Mob.class, llama.getBoundingBox().inflate(SPIT_GUARD_RANGE),
				mob -> mob instanceof Enemy && mob.isAlive() && mob.getTarget() != null
						&& (mob.getTarget() == llama || data.owner().equals(mob.getTarget().getUUID())))) {
			spit(llama, enemy);
			return;
		}
	}

	private static void spit(Llama llama, LivingEntity target) {
		if (use(llama, PetStat.SPIT_GUARD, SPIT_GUARD_COOLDOWN)) {
			llama.performRangedAttack(target, 1.0F);
		}
	}

	// ---------------------------------------------------------------- damage

	/** Damage changes for mounts and their riders (called from {@link com.cmsj.pet.skill.PetAbilities#modifyDamage}). */
	public static float modifyDamage(LivingEntity victim, ServerLevel level, DamageSource source, float damage) {
		if (damage <= 0.0F) {
			return damage;
		}
		Mob mount = isMountPet(victim) ? (Mob) victim : victim instanceof Player player ? mountOf(player) : null;
		if (mount == null) {
			return damage;
		}
		boolean fall = source.is(DamageTypeTags.IS_FALL);
		if (fall) {
			damage *= 1.0F - Math.min(1.0F, PetSkills.stat(mount, PetStat.FALL_GUARD));
		}
		if (has(mount, PetStat.THICK_WOOL) && (fall || source.is(DamageTypeTags.IS_PROJECTILE))) {
			damage *= 1.0F - THICK_WOOL_GUARD;
		}
		if (victim != mount) {
			damage *= 1.0F - Math.min(0.5F, PetSkills.stat(mount, PetStat.RIDER_SHIELD));
		}
		return damage;
	}

	private static void afterDamage(LivingEntity victim, DamageSource source) {
		if (!(victim.level() instanceof ServerLevel level) || !victim.isAlive()) {
			return;
		}
		Mob mount = isMountPet(victim) ? (Mob) victim : victim instanceof Player player ? mountOf(player) : null;
		if (mount == null) {
			return;
		}
		float spur = PetSkills.stat(mount, PetStat.SPUR);
		if (spur > 0.0F && use(mount, PetStat.SPUR, SPUR_COOLDOWN)) {
			effect(mount, MobEffects.SPEED, Math.round(spur * 20.0F), 1);
		}
		if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == mount || Pets.sameTeam(mount, attacker)
				|| !attacker.isAlive()) {
			return;
		}
		boolean melee = source.getDirectEntity() == attacker;
		if (melee && attacker.distanceToSqr(mount) < 25.0 && use(mount, PetStat.STUBBORN_KICK, STUBBORN_KICK_COOLDOWN)) {
			attacker.hurtServer(level, level.damageSources().mobAttack(mount), STUBBORN_KICK_DAMAGE);
			attacker.knockback(1.5, mount.getX() - attacker.getX(), mount.getZ() - attacker.getZ(), level.damageSources().mobAttack(mount), STUBBORN_KICK_DAMAGE);
			level.playSound(null, mount.blockPosition(), SoundEvents.DONKEY_ANGRY, SoundSource.NEUTRAL, 1.0F, 1.0F);
		}
		if (mount instanceof Llama llama && has(llama, PetStat.SPIT_GUARD)) {
			spit(llama, attacker);
		}
		if (use(mount, PetStat.SANDSTORM, SANDSTORM_COOLDOWN)) {
			for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, mount.getBoundingBox().inflate(SANDSTORM_RANGE),
					e -> e.isAlive() && e != mount && !Pets.sameTeam(mount, e) && !mount.hasPassenger(e)
							&& (e == attacker || e instanceof Enemy))) {
				effect(near, MobEffects.BLINDNESS, 60, 0);
				effect(near, MobEffects.SLOWNESS, 60, 1);
			}
			level.sendParticles(ParticleTypes.WHITE_ASH, mount.getX(), mount.getY(0.5), mount.getZ(), 80, 3.0, 1.0, 3.0, 0.05);
			level.playSound(null, mount.blockPosition(), SoundEvents.SAND_BREAK, SoundSource.NEUTRAL, 1.5F, 0.6F);
		}
		if (use(mount, PetStat.GHAST_GUARD, GHAST_GUARD_COOLDOWN)) {
			Vec3 from = new Vec3(mount.getX(), mount.getY(0.5), mount.getZ());
			Vec3 direction = new Vec3(attacker.getX(), attacker.getY(0.5), attacker.getZ()).subtract(from).normalize();
			SmallFireball fireball = new SmallFireball(level, mount, direction);
			fireball.setPos(from.add(direction.scale(mount.getBbWidth() * 0.6)));
			level.addFreshEntity(fireball);
			level.playSound(null, mount.blockPosition(), SoundEvents.GHAST_SHOOT, SoundSource.NEUTRAL, 1.0F, 1.2F);
		}
	}
}
