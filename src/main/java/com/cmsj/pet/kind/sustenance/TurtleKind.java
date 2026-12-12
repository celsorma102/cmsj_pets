package com.cmsj.pet.kind.sustenance;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Set;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Turtle, the shell keeper: egg layer, breath guard and hardshell. */
public final class TurtleKind extends SustenanceKind {
	public static final int BREATH_LOW = 100;
	public static final float HARDSHELL_TAKEN = 0.6F;

	/** The goals that send a vanilla turtle to its home beach, to the sea or to lay eggs: a pet stays with its owner. */
	private static final Set<String> HOMING = Set.of("TurtleGoHomeGoal", "TurtleGoToWaterGoal", "TurtleLayEggGoal", "TurtleTravelGoal");

	public TurtleKind() {
		super("turtle");
	}

	@Override
	public void prepare(Mob pet) {
		((MobAccessor) pet).cmsj$getGoalSelector().removeAllGoals(goal -> HOMING.contains(goal.getClass().getSimpleName()));
	}

	@Override
	public ItemStack common(Mob pet) {
		return new ItemStack(Items.SEAGRASS, 3);
	}

	@Override
	public ItemStack rare(Mob pet) {
		return new ItemStack(Items.TURTLE_SCUTE);
	}

	/** Egg layer: a turtle egg now and then. */
	@Override
	public void extras(ServerLevel level, Mob turtle, List<ItemStack> items) {
		if (has(turtle, PetStat.EGG_LAYER) && turtle.getRandom().nextFloat() < EXTRA_CHANCE) {
			items.add(new ItemStack(Items.TURTLE_EGG));
		}
	}

	/** Breath guard: an owner about to drown nearby can breathe under water. */
	@Override
	public void tick(ServerLevel level, Mob turtle) {
		if (time(turtle) % 20 == 0 && has(turtle, PetStat.BREATH_GUARD)) {
			ServerPlayer owner = nearOwner(turtle, aura(turtle, AURA));
			if (owner != null && owner.isUnderWater() && owner.getAirSupply() < BREATH_LOW) {
				ambient(owner, MobEffects.WATER_BREATHING, duration(turtle, 200), 0);
			}
		}
	}

	/** Hardshell: it takes less damage. */
	@Override
	public float modifyDamageTaken(ServerLevel level, Mob turtle, DamageSource source, float damage) {
		return has(turtle, PetStat.HARDSHELL) ? damage * HARDSHELL_TAKEN : damage;
	}
}
