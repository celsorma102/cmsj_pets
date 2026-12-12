package com.cmsj.pet.kind.combat;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.teamPets;

/** Zombified piglin: nether horde, collective rage and golden meat. */
public final class ZombifiedPiglinKind implements PetKind {
	public static final double HORDE_RANGE = 8.0;
	public static final float HORDE_PER_PIGLIN = 0.1F;
	public static final float HORDE_MAX = 0.4F;
	public static final double RAGE_RANGE = 16.0;
	public static final float NUGGET_HEAL = 3.0F;
	public static final float INGOT_HEAL = 8.0F;

	@Override
	public SkillTree tree() {
		return SkillTrees.get("zombified_piglin");
	}

	/** Angry wild zombified piglins call the others, pets too: a pet never answers a call against its own side. */
	@Override
	public void tick(ServerLevel level, Mob pet) {
		LivingEntity target = ((MobAccessor) pet).cmsj$rawTarget();
		if (target != null && Pets.sameTeam(pet, target)) {
			pet.setTarget(null);
		}
	}

	/** Nether horde: stronger for each zombified piglin of the owner around. */
	@Override
	public float modifyDamageDealt(ServerLevel level, Mob pet, LivingEntity victim, DamageSource source, float damage) {
		PetData data = Pets.get(pet);
		if (data == null || !has(pet, PetStat.NETHER_HORDE)) {
			return damage;
		}
		long others = teamPets(level, data.owner(), pet, HORDE_RANGE).stream()
				.filter(mob -> mob != pet && mob.getType() == EntityTypes.ZOMBIFIED_PIGLIN).count();
		return damage * (1.0F + Math.min(HORDE_MAX, HORDE_PER_PIGLIN * others));
	}

	/** Collective rage: whoever hits it gets the owner's whole pack on them. */
	@Override
	public void afterHurt(ServerLevel level, Mob pet, DamageSource source, float damage) {
		PetData data = Pets.get(pet);
		if (data == null || !has(pet, PetStat.COLLECTIVE_RAGE) || !(source.getEntity() instanceof LivingEntity attacker)
				|| !attacker.isAlive() || Pets.sameTeam(pet, attacker)) {
			return;
		}
		for (Mob ally : teamPets(level, data.owner(), pet, RAGE_RANGE)) {
			if (PetCategory.fights(ally) && ally.getTarget() == null && ally.canAttack(attacker)) {
				ally.setTarget(attacker);
			}
		}
	}

	/** Golden meat: gold nuggets and ingots from the owner heal it. */
	@Override
	public boolean useItem(ServerPlayer owner, Mob pet, ItemStack stack) {
		float heal = stack.is(Items.GOLD_NUGGET) ? NUGGET_HEAL : stack.is(Items.GOLD_INGOT) ? INGOT_HEAL : 0.0F;
		if (heal <= 0.0F || !has(pet, PetStat.GOLDEN_MEAT) || pet.getHealth() >= pet.getMaxHealth() || !(pet.level() instanceof ServerLevel level)) {
			return false;
		}
		pet.heal(heal);
		stack.consume(1, owner);
		level.sendParticles(ParticleTypes.HEART, pet.getX(), pet.getEyeY(), pet.getZ(), 4, 0.4, 0.3, 0.4, 0.0);
		pet.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 1.0F);
		return true;
	}
}
