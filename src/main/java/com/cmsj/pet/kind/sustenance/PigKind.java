package com.cmsj.pet.kind.sustenance;

import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.List;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Pig, the treasure hunter: truffle, full belly and steed. */
public final class PigKind extends SustenanceKind {
	public static final int FULL_BELLY_MIN_FOOD = 3;
	public static final int FULL_BELLY_INTERVAL = 600;
	public static final double FULL_BELLY_BASE = 16.0;
	public static final int STEED_GUARD_COOLDOWN = 400;

	public PigKind() {
		super(SkillTrees.PIG);
	}

	@Override
	public ItemStack common(Mob pet) {
		return new ItemStack(pick(pet, List.of(Items.CARROT, Items.POTATO, Items.BROWN_MUSHROOM, Items.RED_MUSHROOM)));
	}

	@Override
	public ItemStack rare(Mob pet) {
		return new ItemStack(Items.EMERALD);
	}

	@Override
	public void extras(ServerLevel level, Mob pig, List<ItemStack> items) {
		if (has(pig, PetStat.TRUFFLE)) {
			items.add(truffle(level, pig));
		}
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

	@Override
	public void tick(ServerLevel level, Mob pig) {
		if (time(pig) % 20 != 0) {
			return;
		}
		if (has(pig, PetStat.FULL_BELLY)) {
			fullBelly(pig);
		}
		if (has(pig, PetStat.STEED) && pig.getFirstPassenger() instanceof Player rider && Pets.isOwnedBy(pig, rider)) {
			effect(pig, MobEffects.SPEED, 40, 1);
		}
	}

	/** Full belly: the owner nearby never starves and now and then gets saturation. */
	private static void fullBelly(Mob pig) {
		ServerPlayer owner = nearOwner(pig, aura(pig, FULL_BELLY_BASE));
		if (owner == null) {
			return;
		}
		if (owner.getFoodData().getFoodLevel() < FULL_BELLY_MIN_FOOD) {
			owner.getFoodData().setFoodLevel(FULL_BELLY_MIN_FOOD);
		}
		if (PetCooldowns.use(pig, PetStat.FULL_BELLY, FULL_BELLY_INTERVAL)) {
			owner.addEffect(new MobEffectInstance(MobEffects.SATURATION, 2, 0, true, false));
		}
	}

	/** Steed: the pig protects its rider from one hit every 20 s. */
	@Override
	public boolean allowOwnerDamage(ServerLevel level, Mob pig, ServerPlayer owner, DamageSource source, float amount) {
		if (owner.getVehicle() != pig || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || amount <= 0.0F
				|| !PetCooldowns.use(pig, PetStat.STEED, STEED_GUARD_COOLDOWN)) {
			return true;
		}
		level.sendParticles(ParticleTypes.CRIT, owner.getX(), owner.getY(0.5), owner.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
		return false;
	}
}
