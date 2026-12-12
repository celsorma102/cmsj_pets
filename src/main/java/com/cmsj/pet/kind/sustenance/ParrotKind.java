package com.cmsj.pet.kind.sustenance;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.LandOnOwnersShoulderGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Parrot, the lookout: pirate loot, lookout and evasive flight. It never lands on a shoulder (that removes it). */
public final class ParrotKind extends SustenanceKind {
	public static final float EVASIVE_FLIGHT_CHANCE = 0.4F;

	public ParrotKind() {
		super(SkillTrees.PARROT);
	}

	@Override
	public void prepare(Mob parrot) {
		// A parrot on the shoulder is removed from the world, which a pet must not be.
		((MobAccessor) parrot).cmsj$getGoalSelector().removeAllGoals(goal -> goal instanceof LandOnOwnersShoulderGoal);
	}

	@Override
	public ItemStack common(Mob pet) {
		return new ItemStack(Items.FEATHER, 2);
	}

	@Override
	public ItemStack rare(Mob pet) {
		return new ItemStack(Items.MUSIC_DISC_CAT);
	}

	/** Pirate loot: a treasure with every production. */
	@Override
	public void extras(ServerLevel level, Mob parrot, List<ItemStack> items) {
		if (has(parrot, PetStat.PIRATE_LOOT)) {
			items.add(pirateLoot(parrot));
		}
	}

	private static ItemStack pirateLoot(Mob parrot) {
		float roll = parrot.getRandom().nextFloat();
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

	@Override
	public void tick(ServerLevel level, Mob parrot) {
		if (time(parrot) % 40 == 0 && has(parrot, PetStat.LOOKOUT)) {
			lookout(level, parrot);
		}
	}

	/** Lookout: monsters around the owner glow, and the parrot calls out. */
	private static void lookout(ServerLevel level, Mob parrot) {
		ServerPlayer owner = nearOwner(parrot, 32.0);
		if (owner == null) {
			return;
		}
		boolean spotted = false;
		for (Mob mob : level.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(aura(parrot, AURA) + 8.0),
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

	/** Evasive flight: a parrot in the air dodges many attacks. */
	@Override
	public boolean allowDamage(ServerLevel level, Mob parrot, DamageSource source, float amount) {
		if (parrot.onGround() || !has(parrot, PetStat.EVASIVE_FLIGHT) || source.getEntity() == null || Pets.sameTeam(parrot, source.getEntity())
				|| parrot.getRandom().nextFloat() >= EVASIVE_FLIGHT_CHANCE) {
			return true;
		}
		level.sendParticles(ParticleTypes.CLOUD, parrot.getX(), parrot.getY(0.5), parrot.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
		return false;
	}
}
