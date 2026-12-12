package com.cmsj.pet.kind.sustenance;

import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetPassives;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Rabbit, the helper: burrow, lucky foot and blink. */
public final class RabbitKind extends SustenanceKind {
	public static final int BURROW_SIZE = 27;
	public static final double LUCKY_FOOT_BASE = 16.0;
	public static final double LUCKY_LOOT_BASE = 24.0;
	public static final float LUCKY_LOOT_CHANCE = 0.25F;
	public static final int BLINK_COOLDOWN = 400;

	public RabbitKind() {
		super(SkillTrees.RABBIT);
	}

	@Override
	public ItemStack common(Mob pet) {
		return new ItemStack(Items.RABBIT_HIDE);
	}

	@Override
	public ItemStack rare(Mob pet) {
		return new ItemStack(Items.RABBIT_FOOT);
	}

	// ---------------------------------------------------------------- burrow

	/** The rabbit's chest, saved on the rabbit. */
	public static List<ItemStack> burrow(Mob rabbit) {
		List<ItemStack> items = new ArrayList<>(rabbit.getAttachedOrElse(PetAttachments.BURROW, List.of()));
		while (items.size() < BURROW_SIZE) {
			items.add(ItemStack.EMPTY);
		}
		return items;
	}

	/** Puts a produced stack in the rabbit's burrow; returns what did not fit. */
	public static ItemStack storeInBurrow(Mob rabbit, ItemStack stack) {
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

	@Override
	public boolean interact(ServerPlayer owner, Mob rabbit) {
		return openBurrow(owner, rabbit);
	}

	// ---------------------------------------------------------------- lucky foot

	@Override
	public void tick(ServerLevel level, Mob rabbit) {
		if (time(rabbit) % 40 != 0 || !has(rabbit, PetStat.LUCKY_FOOT)) {
			return;
		}
		ServerPlayer owner = nearOwner(rabbit, aura(rabbit, LUCKY_FOOT_BASE));
		if (owner != null) {
			owner.addEffect(new MobEffectInstance(MobEffects.LUCK, 60, 1, true, false));
			owner.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 60, 0, true, false));
		}
	}

	/** Lucky foot: kills by the owner's pets near a lucky rabbit may drop their loot twice. Called by a mixin. */
	public static boolean luckyLoot(DamageSource source, LivingEntity victim) {
		Entity killer = source.getEntity();
		UUID owner = killer instanceof Mob mob && Pets.isPet(mob) ? Pets.teamOf(mob) : null;
		if (owner == null || !(victim.level() instanceof ServerLevel level) || owner.equals(Pets.teamOf(victim))) {
			return false;
		}
		boolean lucky = PetPassives.team(level, owner, victim, LUCKY_LOOT_BASE + 12.0, PetCategory.SUSTENANCE).stream()
				.anyMatch(rabbit -> has(rabbit, PetStat.LUCKY_FOOT) && rabbit.distanceTo(victim) <= aura(rabbit, LUCKY_LOOT_BASE));
		return lucky && victim.getRandom().nextFloat() < LUCKY_LOOT_CHANCE;
	}

	// ---------------------------------------------------------------- blink

	/** Blink: hit, the rabbit vanishes to its owner's side. */
	@Override
	public void afterHurt(ServerLevel level, Mob rabbit, DamageSource source, float damage) {
		if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == rabbit || Pets.sameTeam(rabbit, attacker)) {
			return;
		}
		ServerPlayer owner = nearOwner(rabbit, 64.0);
		if (owner == null || !PetCooldowns.use(rabbit, PetStat.BLINK, BLINK_COOLDOWN)) {
			return;
		}
		rabbit.teleportTo(owner.getX() + 1.0, owner.getY(), owner.getZ() + 1.0);
		rabbit.getNavigation().stop();
		effect(rabbit, MobEffects.INVISIBILITY, duration(rabbit, 60), 0);
		level.sendParticles(ParticleTypes.PORTAL, rabbit.getX(), rabbit.getY(0.5), rabbit.getZ(), 20, 0.3, 0.3, 0.3, 0.1);
		level.playSound(null, rabbit.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 0.6F, 1.6F);
	}
}
