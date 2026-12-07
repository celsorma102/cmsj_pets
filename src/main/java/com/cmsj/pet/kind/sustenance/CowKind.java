package com.cmsj.pet.kind.sustenance;

import com.cmsj.pet.PetCategory;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetPassives;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ClearAllStatusEffectsConsumeEffect;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Cow, healer of the group: enchanted milk, sanctuary and herd bond. */
public final class CowKind extends SustenanceKind {
	public static final int ENCHANTED_MILK_COOLDOWN = 6000;
	public static final int SANCTUARY_INTERVAL = 40;
	public static final double SANCTUARY_BASE = 8.0;
	/** The owner is out of combat this long after the last damage they took. */
	public static final int OUT_OF_COMBAT_TICKS = 100;
	public static final double HERD_RANGE = 12.0;

	/** Owner -> game time of the last damage they took. */
	private static final Map<UUID, Long> OWNER_HURT = new HashMap<>();

	public CowKind() {
		super(SkillTrees.COW);
	}

	@Override
	public ItemStack common(Mob pet) {
		return new ItemStack(Items.LEATHER);
	}

	@Override
	public ItemStack rare(Mob pet) {
		return new ItemStack(Items.MILK_BUCKET);
	}

	@Override
	public void tick(ServerLevel level, Mob cow) {
		if (has(cow, PetStat.ENCHANTED_MILK) && PetCooldowns.ready(cow, PetStat.ENCHANTED_MILK) && Pets.getHunger(cow) >= PetPassives.MIN_HUNGER) {
			PetCooldowns.start(cow, PetStat.ENCHANTED_MILK, ENCHANTED_MILK_COOLDOWN);
			PetPassives.deliver(level, cow, List.of(enchantedMilk(cow)));
			level.playSound(null, cow.blockPosition(), SoundEvents.COW_MILK, SoundSource.NEUTRAL, 1.0F, 1.2F);
		}
		if (time(cow) % SANCTUARY_INTERVAL == 0 && has(cow, PetStat.SANCTUARY)) {
			sanctuary(level, cow);
		}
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

	/** Out of combat, the owner and the owner's pets around the cow heal. */
	private static void sanctuary(ServerLevel level, Mob cow) {
		UUID owner = Pets.teamOf(cow);
		if (owner == null || level.getGameTime() - OWNER_HURT.getOrDefault(owner, Long.MIN_VALUE / 2) < OUT_OF_COMBAT_TICKS) {
			return;
		}
		double range = aura(cow, SANCTUARY_BASE);
		List<LivingEntity> healed = new ArrayList<>(PetPassives.team(level, owner, cow, range, null));
		ServerPlayer player = nearOwner(cow, range);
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

	@Override
	public void afterOwnerHurt(ServerLevel level, Mob cow, ServerPlayer owner, DamageSource source, float damage) {
		OWNER_HURT.put(owner.getUUID(), level.getGameTime());
	}

	/** Herd bond: half the damage the cow takes is shared by the owner's combat pets nearby. */
	@Override
	public float modifyDamageTaken(ServerLevel level, Mob cow, DamageSource source, float damage) {
		UUID owner = Pets.teamOf(cow);
		if (!has(cow, PetStat.HERD_BOND) || damage <= 0.0F || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || owner == null) {
			return damage;
		}
		List<Mob> herd = PetPassives.team(level, owner, cow, HERD_RANGE, PetCategory.COMBAT);
		if (herd.isEmpty()) {
			return damage;
		}
		float shared = damage * 0.5F / herd.size();
		for (Mob mob : herd) {
			mob.hurtServer(level, level.damageSources().magic(), shared);
		}
		return damage * 0.5F;
	}
}
