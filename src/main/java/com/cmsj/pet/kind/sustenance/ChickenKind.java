package com.cmsj.pet.kind.sustenance;

import com.cmsj.pet.PetDowned;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Chicken, the explorer: golden egg, sky ride and phoenix. */
public final class ChickenKind extends SustenanceKind {
	public static final int PHOENIX_DELAY = 200;
	public static final int PHOENIX_COOLDOWN = 12000;
	public static final double SKY_RIDE_BASE = 16.0;

	public ChickenKind() {
		super(SkillTrees.CHICKEN);
	}

	@Override
	public ItemStack common(Mob pet) {
		return new ItemStack(Items.EGG);
	}

	@Override
	public ItemStack rare(Mob pet) {
		return new ItemStack(Items.GOLD_NUGGET, 3);
	}

	/** Golden egg: gold with every production. */
	@Override
	public void extras(ServerLevel level, Mob chicken, List<ItemStack> items) {
		if (has(chicken, PetStat.GOLDEN_EGG)) {
			float roll = chicken.getRandom().nextFloat();
			items.add(roll < 0.15F ? new ItemStack(Items.GOLD_INGOT) : new ItemStack(Items.GOLD_NUGGET, 2 + chicken.getRandom().nextInt(3)));
		}
	}

	/** Sky ride: the owner falling nearby floats down. */
	@Override
	public void tick(ServerLevel level, Mob chicken) {
		if (time(chicken) % 5 != 0 || !has(chicken, PetStat.SKY_RIDE)) {
			return;
		}
		ServerPlayer owner = nearOwner(chicken, aura(chicken, SKY_RIDE_BASE));
		if (owner != null && !owner.onGround() && owner.fallDistance > 3.0 && !owner.getAbilities().flying) {
			owner.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0, true, false));
		}
	}

	/** Phoenix: a downed chicken gets up on its own after 10 s, once every 10 min. */
	@Override
	public boolean getUpAlone(ServerLevel level, Mob chicken, int ticksLeft) {
		if (PetDowned.downedTicks() - ticksLeft < PHOENIX_DELAY || !PetCooldowns.use(chicken, PetStat.PHOENIX, PHOENIX_COOLDOWN)) {
			return false;
		}
		PetDowned.revive(chicken);
		level.sendParticles(ParticleTypes.FLAME, chicken.getX(), chicken.getY(0.5), chicken.getZ(), 30, 0.4, 0.5, 0.4, 0.05);
		return true;
	}
}
