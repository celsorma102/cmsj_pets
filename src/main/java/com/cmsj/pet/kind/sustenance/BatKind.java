package com.cmsj.pet.kind.sustenance;

import com.cmsj.mixin.BatAccessor;
import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.goal.PetFleeGoal;
import com.cmsj.pet.goal.PetFollowOwnerGoal;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;
import static com.cmsj.pet.PetHelpers.owner;

/**
 * Bat, the cave scout: cave forager, night eyes and nocturnal. A bat has no navigation to follow with (it flutters on
 * its own), so this kind steers its flight target itself and brings it back when it falls far behind.
 */
public final class BatKind extends SustenanceKind {
	public static final double FOLLOW_START = 5.0;
	public static final double TELEPORT_DISTANCE = 32.0;
	public static final float NOCTURNAL_TAKEN = 0.6F;

	private static final List<Item> CAVE_GOODS = List.of(Items.AMETHYST_SHARD, Items.GLOW_BERRIES, Items.RAW_COPPER, Items.GLOW_LICHEN);

	public BatKind() {
		super("bat");
	}

	@Override
	public void prepare(Mob pet) {
		var goals = ((MobAccessor) pet).cmsj$getGoalSelector();
		goals.removeAllGoals(goal -> goal instanceof PetFollowOwnerGoal || goal instanceof PetFleeGoal);
	}

	@Override
	public ItemStack common(Mob pet) {
		return new ItemStack(Items.BONE_MEAL, 2);
	}

	@Override
	public ItemStack rare(Mob pet) {
		return new ItemStack(Items.AMETHYST_SHARD, 2);
	}

	/** Cave forager: something from the caves now and then. */
	@Override
	public void extras(ServerLevel level, Mob bat, List<ItemStack> items) {
		if (has(bat, PetStat.CAVE_FORAGER) && bat.getRandom().nextFloat() < EXTRA_CHANCE) {
			items.add(new ItemStack(pick(bat, CAVE_GOODS), 2));
		}
	}

	@Override
	public void tick(ServerLevel level, Mob pet) {
		if (!(pet instanceof Bat bat)) {
			return;
		}
		follow(level, bat);
		// Night eyes: the owner nearby sees in the dark.
		if (time(bat) % 60 == 0 && has(bat, PetStat.NIGHT_SIGHT)) {
			ServerPlayer owner = nearOwner(bat, aura(bat, AURA));
			if (owner != null) {
				ambient(owner, MobEffects.NIGHT_VISION, duration(bat, 400), 0);
			}
		}
	}

	/** Keeps the flight target near the owner while following, and brings the bat to them when it is lost. */
	private static void follow(ServerLevel level, Bat bat) {
		ServerPlayer owner = owner(bat);
		if (owner == null || owner.level() != level || Pets.getOrder(bat) != PetOrder.FOLLOW) {
			return;
		}
		double distance = bat.distanceTo(owner);
		if (distance > TELEPORT_DISTANCE) {
			bat.setResting(false);
			bat.snapTo(owner.getX(), owner.getY() + 1.5, owner.getZ(), bat.getYRot(), bat.getXRot());
		} else if (distance > FOLLOW_START) {
			// Hanging from a ceiling, it would let the owner walk away.
			bat.setResting(false);
			((BatAccessor) bat).cmsj$setTargetPosition(BlockPos.containing(owner.getX() + bat.getRandom().nextInt(3) - 1,
					owner.getY() + 1.5 + bat.getRandom().nextInt(2), owner.getZ() + bat.getRandom().nextInt(3) - 1));
		}
	}

	/** Nocturnal: at night it takes less damage. */
	@Override
	public float modifyDamageTaken(ServerLevel level, Mob bat, DamageSource source, float damage) {
		return has(bat, PetStat.NOCTURNAL) && level.isDarkOutside() ? damage * NOCTURNAL_TAKEN : damage;
	}
}
