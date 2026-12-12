package com.cmsj.pet.kind.sustenance;

import com.cmsj.pet.PetMinions;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Cat, guardian against creepers: hunter gift, creeper ward and nine lives. */
public final class CatKind extends SustenanceKind {
	public static final int NINE_LIVES_COOLDOWN = 6000;

	/** What vanilla cats bring their owner in the morning. */
	private static final List<Item> GIFTS = List.of(Items.RABBIT_HIDE, Items.RABBIT_FOOT, Items.CHICKEN, Items.FEATHER, Items.ROTTEN_FLESH,
			Items.STRING, Items.PHANTOM_MEMBRANE);

	public CatKind() {
		super(SkillTrees.CAT);
	}

	@Override
	public ItemStack common(Mob pet) {
		return new ItemStack(Items.STRING);
	}

	@Override
	public ItemStack rare(Mob pet) {
		return new ItemStack(Items.PHANTOM_MEMBRANE);
	}

	/** Hunter gift: a vanilla cat's gift with every production. */
	@Override
	public void extras(ServerLevel level, Mob cat, List<ItemStack> items) {
		if (has(cat, PetStat.HUNTER_GIFT)) {
			items.add(new ItemStack(pick(cat, GIFTS)));
		}
	}

	@Override
	public void tick(ServerLevel level, Mob cat) {
		if (time(cat) % 10 == 0 && has(cat, PetStat.CREEPER_WARD)) {
			creeperWard(level, cat);
		}
	}

	/** Creeper ward: creepers and phantoms near the owner calm down, like around vanilla cats. */
	public static void creeperWard(ServerLevel level, Mob cat) {
		ServerPlayer owner = nearOwner(cat, 32.0);
		if (owner == null) {
			return;
		}
		for (Mob mob : level.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(aura(cat, AURA)),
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

	/** Nine lives: a cat that would go down lands on its feet instead, once every 5 minutes. */
	@Override
	public boolean allowDeath(ServerLevel level, Mob cat, DamageSource source, float amount) {
		if (PetMinions.isMinion(cat) || source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD)
				|| !PetCooldowns.use(cat, PetStat.NINE_LIVES, NINE_LIVES_COOLDOWN)) {
			return true;
		}
		cat.setHealth(cat.getMaxHealth() * 0.5F);
		ambient(cat, MobEffects.RESISTANCE, 60, 1);
		ambient(cat, MobEffects.SPEED, 100, 1);
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, cat.getX(), cat.getY(0.5), cat.getZ(), 20, 0.3, 0.3, 0.3, 0.2);
		level.playSound(null, cat.blockPosition(), SoundEvents.CAT_PURREOW_BABY.value(), SoundSource.NEUTRAL, 1.0F, 1.0F);
		return false;
	}
}
