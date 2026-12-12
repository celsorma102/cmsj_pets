package com.cmsj.pet.kind;

import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;

/**
 * Mounts: they never pick fights. They carry their owner (and friends), keep the owner's things in saddlebags and
 * look after their riders. Only one is out at a time. What each mount does on its own is in its
 * {@link com.cmsj.pet.kind.mount.MountKind}.
 */
public final class PetMounts {
	/** Saddlebag rows from Deep Bags, on top of the Saddlebags skill. */
	public static final int DEEP_BAGS_ROWS = 3;
	public static final int MAX_BAG_ROWS = 6;
	public static final int COLLECT_INTERVAL = 10;
	public static final int NIGHT_EYES_TICKS = 300;
	public static final int SPUR_COOLDOWN = 200;

	private PetMounts() {
	}

	public static void init() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> afterDamage(entity, source));
	}

	// ---------------------------------------------------------------- helpers

	public static boolean isMountPet(@Nullable Entity entity) {
		return entity instanceof Mob mob && Pets.isPet(mob) && PetCategory.isMount(mob) && !PetDowned.isDowned(mob);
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


	// ---------------------------------------------------------------- saddlebags

	/** Rows of 9 slots of the mount's saddlebags: 0 without the skill. */
	public static int bagRows(Mob mount) {
		int rows = Math.round(PetSkills.stat(mount, PetStat.SADDLEBAGS));
		if (rows > 0 && has(mount, PetStat.DEEP_BAGS)) {
			rows += DEEP_BAGS_ROWS;
		}
		// Merchant bag (trader llama): one more row, even without saddlebags.
		if (has(mount, PetStat.MERCHANT_BAG)) {
			rows++;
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
		ServerPlayer owner = ownerRiding(mount);
		int time = mount.tickCount + mount.getId();
		if (owner != null) {
			if (time % COLLECT_INTERVAL == 0) {
				collect(level, mount, owner);
			}
			if (time % 100 == 0 && has(mount, PetStat.NIGHT_EYES)) {
				effect(owner, MobEffects.NIGHT_VISION, NIGHT_EYES_TICKS, 0);
			}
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
		if (source.is(DamageTypeTags.IS_FALL)) {
			damage *= 1.0F - Math.min(1.0F, PetSkills.stat(mount, PetStat.FALL_GUARD));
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
		if (spur > 0.0F && PetCooldowns.use(mount, PetStat.SPUR, SPUR_COOLDOWN)) {
			effect(mount, MobEffects.SPEED, Math.round(spur * 20.0F), 1);
		}
	}
}
