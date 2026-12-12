package com.cmsj.pet.kind.mount;

import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetMounts;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.teamPets;

/** Trader llama: always steerable, plus merchant caravan, merchant bag and escort. */
public final class TraderLlamaKind extends MountKind {
	public static final double CARAVAN_RANGE = 16.0;
	public static final int EMERALD_EVERY = 24000;
	public static final float EMERALD_CHANCE = 0.05F;
	public static final int ESCORT_COOLDOWN = 40;
	public static final int ESCORT_WEAKNESS_TICKS = 100;
	public static final double ESCORT_RANGE = 16.0;

	public TraderLlamaKind() {
		super("trader_llama");
	}

	@Override
	public void tick(ServerLevel level, Mob pet) {
		if (!(pet instanceof Llama llama)) {
			return;
		}
		// A trader llama is a pack animal of the road: its owner can always steer it.
		LlamaKind.trek(llama, true);
		int time = llama.tickCount + llama.getId();
		if (time % 20 == 0 && has(llama, PetStat.MERCHANT_CARAVAN)) {
			caravan(level, llama);
		}
		if (time % EMERALD_EVERY == 0 && has(llama, PetStat.MERCHANT_BAG) && llama.getRandom().nextFloat() < EMERALD_CHANCE) {
			ItemStack left = PetMounts.stash(llama, new ItemStack(Items.EMERALD));
			if (!left.isEmpty()) {
				llama.spawnAtLocation(level, left);
			}
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, llama.getX(), llama.getEyeY(), llama.getZ(), 8, 0.3, 0.3, 0.3, 0.0);
		}
	}

	/** Merchant caravan: the owner's other llamas around walk faster. */
	private static void caravan(ServerLevel level, Llama leader) {
		PetData data = Pets.get(leader);
		if (data == null) {
			return;
		}
		for (Mob other : teamPets(level, data.owner(), leader, CARAVAN_RANGE)) {
			if (other != leader && other instanceof Llama) {
				effect(other, MobEffects.SPEED, 40, 0);
			}
		}
	}

	/** Escort: spits at whoever hits the llama or its rider and calls the owner's fighters on them. */
	@Override
	protected void answer(ServerLevel level, Mob mount, LivingEntity attacker, DamageSource source) {
		if (!(mount instanceof Llama llama) || !PetCooldowns.use(llama, PetStat.ESCORT, ESCORT_COOLDOWN)) {
			return;
		}
		llama.performRangedAttack(attacker, 1.0F);
		PetData data = Pets.get(llama);
		if (data == null) {
			return;
		}
		for (Mob fighter : teamPets(level, data.owner(), llama, ESCORT_RANGE)) {
			if (PetCategory.fights(fighter) && fighter.getTarget() == null && fighter.canAttack(attacker)) {
				fighter.setTarget(attacker);
			}
		}
	}

	/** Escort: the spit weakens. */
	@Override
	public void afterHit(ServerLevel level, Mob llama, LivingEntity victim, DamageSource source, float damage) {
		if (source.getDirectEntity() instanceof LlamaSpit && has(llama, PetStat.ESCORT) && victim.isAlive()) {
			effect(victim, MobEffects.WEAKNESS, ESCORT_WEAKNESS_TICKS, 0);
		}
	}
}
