package com.cmsj.pet.kind;

import com.cmsj.mixin.FoxAccessor;
import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.PetData;
import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.GolemRandomStrollInVillageGoal;
import net.minecraft.world.entity.ai.goal.LandOnOwnersShoulderGoal;
import net.minecraft.world.entity.ai.goal.MoveBackToVillageGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.illager.Evoker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What each kind of vanilla mob needs to work as a pet while keeping its own behaviour:
 * <ul>
 *     <li>Bee: never goes home to a hive, is angry while it has a target (vanilla bees only attack when angry),
 *     and its stinger grows back instead of the bee dying.</li>
 *     <li>Fox: trusts its owner (vanilla foxes run from players) and brings the items it finds to the owner.</li>
 *     <li>Allay: likes its owner, so it fetches items for them like a vanilla allay given an item.</li>
 *     <li>Horse: tamed by its owner, so it can be saddled and ridden.</li>
 *     <li>Breeze (brain AI): its attack target follows the pet's target, see the breeze sensor mixin.</li>
 *     <li>Zombie: no reinforcements and no drowned conversion; blaze: fireballs don't set blocks on fire;
 *     witch: harmful potions spare the owner's side (mixins).</li>
 * </ul>
 */
public final class PetKinds {
	/** A stinger grows back after this many ticks (10 s), less with the Regrowth skill. */
	public static final int STINGER_REGROW_TICKS = 200;
	/** Foxes pick up items this far away (more with Forager). */
	public static final double FOX_COLLECT_RADIUS = 4.0;

	private static final Map<UUID, Integer> STINGER_TIMERS = new HashMap<>();

	private PetKinds() {
	}

	/** Can {@code player} capture this mob, as far as vanilla ownership goes (tamed wolves, horses…)? */
	public static boolean ownedBySomeoneElse(Mob mob, Player player) {
		if (mob instanceof OwnableEntity ownable) {
			EntityReference<LivingEntity> owner = ownable.getOwnerReference();
			return owner != null && !owner.getUUID().equals(player.getUUID());
		}
		return false;
	}

	/** Called when a mob becomes a pet or is loaded as one, after its owner goals were set. */
	public static void prepare(Mob mob) {
		PetData data = Pets.get(mob);
		if (data == null) {
			return;
		}
		if (mob instanceof Bee) {
			// No hive, no breeding: a pet bee stays with its owner.
			((MobAccessor) mob).cmsj$getGoalSelector().removeAllGoals(goal -> goal instanceof BreedGoal
					|| goal.getClass().getSimpleName().contains("Hive"));
		}
		if (mob instanceof Fox fox) {
			((FoxAccessor) fox).cmsj$trust(EntityReference.of(data.owner()));
		}
		if (mob instanceof Enderman) {
			// A pet enderman doesn't take blocks from the world (nor drop the ones it holds around).
			((MobAccessor) mob).cmsj$getGoalSelector().removeAllGoals(goal -> goal.getClass().getSimpleName().contains("TakeBlock")
					|| goal.getClass().getSimpleName().contains("LeaveBlock"));
		}
		if (mob instanceof Evoker) {
			// Vanilla evokers run from players (their owner too) and turn blue sheep red.
			((MobAccessor) mob).cmsj$getGoalSelector().removeAllGoals(goal -> goal instanceof AvoidEntityGoal<?>
					|| goal.getClass().getSimpleName().contains("Wololo"));
		}
		if (mob instanceof Parrot) {
			// A parrot on the shoulder is removed from the world, which a pet must not be.
			((MobAccessor) mob).cmsj$getGoalSelector().removeAllGoals(goal -> goal instanceof LandOnOwnersShoulderGoal);
		}
		if (mob instanceof IronGolem) {
			// A pet iron golem follows its owner instead of going back to its village.
			((MobAccessor) mob).cmsj$getGoalSelector().removeAllGoals(goal -> goal instanceof MoveBackToVillageGoal
					|| goal instanceof GolemRandomStrollInVillageGoal);
		}
		if (mob instanceof Raider raider) {
			// A pet illager never joins a raid.
			raider.setCanJoinRaid(false);
		}
	}

	/** Called every server tick for every standing pet. */
	public static void tick(Mob mob) {
		if (!(mob.level() instanceof ServerLevel level)) {
			return;
		}
		PetData data = Pets.get(mob);
		if (data == null) {
			return;
		}
		if (mob instanceof Bee bee) {
			tickBee(bee);
		}
		if (mob.tickCount % 20 == 0) {
			ServerPlayer owner = level.getServer().getPlayerList().getPlayer(data.owner());
			if (mob instanceof Allay allay) {
				allay.getBrain().setMemory(MemoryModuleType.LIKED_PLAYER, data.owner());
			}
			if (mob instanceof AbstractHorse horse && !horse.isTamed() && owner != null) {
				horse.tameWithName(owner);
			}
			// Cats and parrots: tamed by the owner, so they trust them (untamed cats run from players).
			if (mob instanceof TamableAnimal tamable && !tamable.isTame() && owner != null) {
				tamable.tame(owner);
			}
		}
		if (mob instanceof Fox && mob.tickCount % 10 == 0) {
			collectItems(mob, level, data);
		}
	}

	// ---------------------------------------------------------------- bee

	private static void tickBee(Bee bee) {
		LivingEntity target = bee.getTarget();
		if (target != null && target.isAlive() && !bee.hasStung()) {
			// Vanilla bees only attack while angry.
			bee.setTimeToRemainAngry(40L);
		}
	}

	/**
	 * Called by the bee mixin each AI step while the pet bee has stung: counts until the stinger grows back.
	 *
	 * @return true when the stinger grew back
	 */
	public static boolean stingerRegrown(Bee bee) {
		int needed = Math.max(20, Math.round(STINGER_REGROW_TICKS * (1.0F - Math.min(0.75F, PetSkills.stat(bee, PetStat.STINGER)))));
		int ticks = STINGER_TIMERS.merge(bee.getUUID(), 1, Integer::sum);
		if (ticks >= needed) {
			STINGER_TIMERS.remove(bee.getUUID());
			return true;
		}
		return false;
	}

	// ---------------------------------------------------------------- fox

	/** Foxes bring nearby items to their owner, like a retriever. */
	private static void collectItems(Mob fox, ServerLevel level, PetData data) {
		ServerPlayer owner = level.getServer().getPlayerList().getPlayer(data.owner());
		if (owner == null || owner.level() != level || owner.distanceToSqr(fox) > 32.0 * 32.0 || !owner.isAlive()) {
			return;
		}
		double radius = FOX_COLLECT_RADIUS + PetSkills.stat(fox, PetStat.COLLECT_RADIUS);
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, fox.getBoundingBox().inflate(radius),
				item -> item.isAlive() && !item.hasPickUpDelay())) {
			giveTo(owner, item);
		}
	}

	/** Moves an item on the ground into a player's inventory (what does not fit stays on the ground). */
	public static void giveTo(ServerPlayer player, ItemEntity item) {
		ItemStack stack = item.getItem();
		int before = stack.getCount();
		ItemStack copy = stack.copy();
		player.getInventory().add(copy);
		int taken = before - copy.getCount();
		if (taken <= 0) {
			return;
		}
		player.take(item, taken);
		if (copy.isEmpty()) {
			item.discard();
		} else {
			item.setItem(copy);
		}
		player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F, 1.6F);
	}
}
