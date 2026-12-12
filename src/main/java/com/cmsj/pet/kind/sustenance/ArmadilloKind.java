package com.cmsj.pet.kind.sustenance;

import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Armadillo, the armourer: armor smith, shell guard and spiked shell. */
public final class ArmadilloKind extends SustenanceKind {
	public static final float ARMOR_SMITH_SHARE = 0.1F;
	public static final float SHELL_GUARD_HEALTH = 0.4F;
	public static final int SHELL_GUARD_COOLDOWN = 1200;
	public static final float SPIKED_SHELL_DAMAGE = 2.0F;

	public ArmadilloKind() {
		super(SkillTrees.ARMADILLO);
	}

	@Override
	public ItemStack common(Mob pet) {
		return new ItemStack(Items.ARMADILLO_SCUTE);
	}

	@Override
	public ItemStack rare(Mob pet) {
		return new ItemStack(Items.ARMADILLO_SCUTE, 3);
	}

	/** Armor smith: each production mends the owner's most worn armor piece. */
	@Override
	public void extras(ServerLevel level, Mob armadillo, List<ItemStack> items) {
		if (has(armadillo, PetStat.ARMOR_SMITH)) {
			ServerPlayer owner = nearOwner(armadillo, 32.0);
			if (owner != null) {
				repairArmor(level, owner);
			}
		}
	}

	/** The owner's most worn armor piece gets back 10% of its durability. Returns true if one was mended. */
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

	/** Shell guard: the owner at low health gets a shell (Resistance II and Absorption). */
	@Override
	public void afterOwnerHurt(ServerLevel level, Mob armadillo, ServerPlayer owner, DamageSource source, float damage) {
		double range = aura(armadillo, AURA);
		if (owner.getHealth() >= owner.getMaxHealth() * SHELL_GUARD_HEALTH || armadillo.distanceToSqr(owner) > range * range
				|| !PetCooldowns.use(armadillo, PetStat.SHELL_GUARD, SHELL_GUARD_COOLDOWN)) {
			return;
		}
		ambient(owner, MobEffects.RESISTANCE, duration(armadillo, 100), 1);
		ambient(owner, MobEffects.ABSORPTION, duration(armadillo, 200), 0);
		level.sendParticles(ParticleTypes.WAX_ON, owner.getX(), owner.getY(0.5), owner.getZ(), 20, 0.4, 0.6, 0.4, 0.0);
		level.playSound(null, owner.blockPosition(), SoundEvents.ARMADILLO_ROLL, SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	/** Spiked shell: whoever hits the armadillo up close is hurt back, twice as much while it is rolled up. */
	@Override
	public void afterHurt(ServerLevel level, Mob armadillo, DamageSource source, float damage) {
		if (!has(armadillo, PetStat.SPIKED_SHELL) || !(source.getEntity() instanceof LivingEntity attacker) || attacker == armadillo
				|| Pets.sameTeam(armadillo, attacker) || source.getDirectEntity() != attacker || source.is(DamageTypes.THORNS)) {
			return;
		}
		float spikes = SPIKED_SHELL_DAMAGE * (armadillo instanceof Armadillo rolled && rolled.isScared() ? 2.0F : 1.0F);
		attacker.hurtServer(level, level.damageSources().thorns(armadillo), spikes);
		attacker.knockback(0.6, armadillo.getX() - attacker.getX(), armadillo.getZ() - attacker.getZ(), source, 0.0F);
	}
}
