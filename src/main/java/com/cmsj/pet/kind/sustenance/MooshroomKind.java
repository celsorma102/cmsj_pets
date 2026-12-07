package com.cmsj.pet.kind.sustenance;

import com.cmsj.pet.PetData;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SuspiciousStewEffects;

import java.util.List;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.has;

/** Mooshroom, the cook: suspicious stew, mushroom feast and spore cloud. */
public final class MooshroomKind extends SustenanceKind {
	public static final int MUSHROOM_FEAST_INTERVAL = 200;
	public static final int SPORE_CLOUD_COOLDOWN = 200;

	private static final List<Holder<MobEffect>> STEW_EFFECTS = List.of(MobEffects.NIGHT_VISION, MobEffects.SATURATION, MobEffects.REGENERATION,
			MobEffects.JUMP_BOOST, MobEffects.FIRE_RESISTANCE);

	public MooshroomKind() {
		super(SkillTrees.MOOSHROOM);
	}

	@Override
	public ItemStack common(Mob pet) {
		boolean brown = pet instanceof MushroomCow mooshroom && mooshroom.getVariant() == MushroomCow.Variant.BROWN;
		return new ItemStack(brown ? Items.BROWN_MUSHROOM : Items.RED_MUSHROOM, 2);
	}

	@Override
	public ItemStack rare(Mob pet) {
		return new ItemStack(Items.MUSHROOM_STEW);
	}

	@Override
	public void extras(ServerLevel level, Mob mooshroom, List<ItemStack> items) {
		if (has(mooshroom, PetStat.SUSPICIOUS_STEW) && mooshroom.getRandom().nextFloat() < EXTRA_CHANCE) {
			items.add(suspiciousStew(mooshroom));
		}
	}

	/** A suspicious stew with one good effect. */
	public static ItemStack suspiciousStew(Mob mooshroom) {
		Holder<MobEffect> effect = pick(mooshroom, STEW_EFFECTS);
		ItemStack stew = new ItemStack(Items.SUSPICIOUS_STEW);
		int ticks = effect == MobEffects.SATURATION ? 10 : duration(mooshroom, 200);
		stew.set(DataComponents.SUSPICIOUS_STEW_EFFECTS, new SuspiciousStewEffects(List.of(new SuspiciousStewEffects.Entry(effect, ticks))));
		return stew;
	}

	@Override
	public void tick(ServerLevel level, Mob mooshroom) {
		if (time(mooshroom) % MUSHROOM_FEAST_INTERVAL == 0 && has(mooshroom, PetStat.MUSHROOM_FEAST)) {
			mushroomFeast(level, mooshroom);
		}
	}

	/** Mushroom feast: the owner's pets around eat a little. */
	private static void mushroomFeast(ServerLevel level, Mob mooshroom) {
		UUID owner = Pets.teamOf(mooshroom);
		if (owner == null) {
			return;
		}
		boolean fed = false;
		for (Mob mob : level.getEntitiesOfClass(Mob.class, mooshroom.getBoundingBox().inflate(aura(mooshroom, AURA) / 2.0),
				mob -> mob.isAlive() && Pets.isPet(mob) && !PetMinions.isMinion(mob) && owner.equals(Pets.teamOf(mob)))) {
			if (Pets.getHunger(mob) < PetData.MAX_HUNGER) {
				Pets.setHunger(mob, Math.min(PetData.MAX_HUNGER, Pets.getHunger(mob) + 1.0F));
				fed = true;
			}
		}
		if (fed) {
			level.sendParticles(ParticleTypes.MYCELIUM, mooshroom.getX(), mooshroom.getY(0.5), mooshroom.getZ(), 20, 1.5, 0.3, 1.5, 0.0);
			level.playSound(null, mooshroom.blockPosition(), SoundEvents.MOOSHROOM_EAT, SoundSource.NEUTRAL, 0.6F, 1.0F);
		}
	}

	/** Spore cloud: hit, the mooshroom sickens the enemies around. */
	@Override
	public void afterHurt(ServerLevel level, Mob mooshroom, DamageSource source, float damage) {
		if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == mooshroom || Pets.sameTeam(mooshroom, attacker)
				|| !PetCooldowns.use(mooshroom, PetStat.SPORE_CLOUD, SPORE_CLOUD_COOLDOWN)) {
			return;
		}
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, mooshroom.getBoundingBox().inflate(4.0),
				entity -> entity.isAlive() && !Pets.sameTeam(mooshroom, entity) && !(entity instanceof Player))) {
			ambient(near, MobEffects.NAUSEA, 100, 0);
			ambient(near, MobEffects.POISON, 60, 0);
		}
		level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, mooshroom.getX(), mooshroom.getY(0.5), mooshroom.getZ(), 60, 2.0, 1.0, 2.0, 0.0);
		level.sendParticles(ParticleTypes.MYCELIUM, mooshroom.getX(), mooshroom.getY(0.5), mooshroom.getZ(), 40, 2.0, 1.0, 2.0, 0.0);
	}
}
