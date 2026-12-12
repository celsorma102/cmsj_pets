package com.cmsj.pet.kind.sustenance;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.mixin.OcelotAccessor;
import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Ocelot, the jungle scout: jungle forager, silent stride and feline dodge. */
public final class OcelotKind extends SustenanceKind {
	public static final float DODGE_CHANCE = 0.3F;

	private static final List<Item> JUNGLE_GOODS = List.of(Items.MELON_SLICE, Items.BAMBOO, Items.VINE, Items.COCOA_BEANS, Items.JUNGLE_SAPLING);

	public OcelotKind() {
		super("ocelot");
	}

	@Override
	public void prepare(Mob pet) {
		// It trusts its owner (and the people around), so it never runs from them like a wild ocelot.
		if (pet instanceof Ocelot ocelot) {
			((OcelotAccessor) ocelot).cmsj$setTrusting(true);
		}
		((MobAccessor) pet).cmsj$getGoalSelector().removeAllGoals(goal -> goal instanceof AvoidEntityGoal);
	}

	@Override
	public ItemStack common(Mob pet) {
		return new ItemStack(Items.COCOA_BEANS, 2);
	}

	@Override
	public ItemStack rare(Mob pet) {
		return new ItemStack(Items.EMERALD);
	}

	/** Jungle forager: something from the jungle now and then. */
	@Override
	public void extras(ServerLevel level, Mob ocelot, List<ItemStack> items) {
		if (has(ocelot, PetStat.JUNGLE_FORAGER) && ocelot.getRandom().nextFloat() < EXTRA_CHANCE) {
			items.add(new ItemStack(pick(ocelot, JUNGLE_GOODS), 2));
		}
	}

	/** Silent stride: the owner nearby is quick on their feet. */
	@Override
	public void tick(ServerLevel level, Mob ocelot) {
		if (time(ocelot) % 20 == 0 && has(ocelot, PetStat.SILENT_STRIDE)) {
			ServerPlayer owner = nearOwner(ocelot, aura(ocelot, AURA));
			if (owner != null) {
				ambient(owner, MobEffects.SPEED, duration(ocelot, 100), 0);
			}
		}
	}

	/** Feline dodge: it slips away from some attacks. */
	@Override
	public boolean allowDamage(ServerLevel level, Mob ocelot, DamageSource source, float amount) {
		if (!has(ocelot, PetStat.FELINE_DODGE) || source.getEntity() == null || Pets.sameTeam(ocelot, source.getEntity())
				|| ocelot.getRandom().nextFloat() >= DODGE_CHANCE) {
			return true;
		}
		level.sendParticles(ParticleTypes.CLOUD, ocelot.getX(), ocelot.getY(0.5), ocelot.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
		return false;
	}
}
