package com.cmsj.pet.kind.sustenance;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Panda, the gentle giant: bamboo feast, calming presence and thick fur. */
public final class PandaKind extends SustenanceKind {
	public static final float PLUSH_FUR_TAKEN = 0.7F;

	public PandaKind() {
		super("panda");
	}

	@Override
	public void prepare(Mob pet) {
		// A worried panda runs from players; this one lives with them.
		((MobAccessor) pet).cmsj$getGoalSelector().removeAllGoals(goal -> goal instanceof AvoidEntityGoal);
	}

	@Override
	public ItemStack common(Mob pet) {
		return new ItemStack(Items.BAMBOO, 3);
	}

	@Override
	public ItemStack rare(Mob pet) {
		return new ItemStack(Items.BAMBOO_BLOCK, 2);
	}

	/** Bamboo feast: more bamboo with every production, and sometimes a whole block. */
	@Override
	public void extras(ServerLevel level, Mob panda, List<ItemStack> items) {
		if (has(panda, PetStat.BAMBOO_FEAST)) {
			items.add(new ItemStack(Items.BAMBOO, 3));
			if (panda.getRandom().nextFloat() < EXTRA_CHANCE) {
				items.add(new ItemStack(Items.BAMBOO_BLOCK));
			}
		}
	}

	/** Calming presence: a hurt owner nearby slowly recovers. */
	@Override
	public void tick(ServerLevel level, Mob panda) {
		if (time(panda) % 40 == 0 && has(panda, PetStat.CALMING_PRESENCE)) {
			ServerPlayer owner = nearOwner(panda, aura(panda, AURA));
			if (owner != null && owner.getHealth() < owner.getMaxHealth()) {
				ambient(owner, MobEffects.REGENERATION, duration(panda, 80), 0);
			}
		}
	}

	/** Thick fur: it takes less damage. */
	@Override
	public float modifyDamageTaken(ServerLevel level, Mob panda, DamageSource source, float damage) {
		return has(panda, PetStat.PLUSH_FUR) ? damage * PLUSH_FUR_TAKEN : damage;
	}
}
