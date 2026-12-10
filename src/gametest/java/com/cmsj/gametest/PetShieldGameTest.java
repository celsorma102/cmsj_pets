package com.cmsj.gametest;

import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.skill.PetSkills;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.UUID;

/**
 * A zombie pet with a shield in its off hand raises it when an enemy comes for it, and the shield stops a frontal hit;
 * without the shield the same hit hurts. A skeleton pet with a bow never blocks. Shieldbearer sends part of a blocked hit back.
 */
public class PetShieldGameTest implements FabricClientGameTest {
	private static final float HIT = 4.0F;
	private static final List<String> SHIELDBEARER = List.of("vigor", "vigor", "vigor", "vigor", "vigor", "shieldbearer", "shieldbearer");
	private static final int MAX_WAIT_TICKS = 60;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getServer().runCommand("time set day");
			singleplayer.getServer().runCommand("gamerule spawn_mobs false");
			singleplayer.getServer().runCommand("gamemode creative @a");
			context.waitTicks(20);

			UUID[] ids = singleplayer.getServer().computeOnServer(server -> {
				ServerPlayer player = player(server);
				ServerLevel level = player.level();
				Mob zombie = pet(level, player, EntityTypes.ZOMBIE, -2.0);
				zombie.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
				Mob archer = pet(level, player, EntityTypes.SKELETON, 2.0);
				archer.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
				archer.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
				// Two wild enemies that stand still and want the pets.
				Mob enemy = enemy(level, player, zombie, -2.0);
				Mob other = enemy(level, player, archer, 2.0);
				return new UUID[]{zombie.getUUID(), archer.getUUID(), enemy.getUUID(), other.getUUID()};
			});

			boolean blocking = false;
			for (int tick = 0; tick < MAX_WAIT_TICKS && !blocking; tick += 5) {
				context.waitTicks(5);
				blocking = singleplayer.getServer().computeOnServer(server -> mob(server, ids[0]).isBlocking());
			}
			if (!blocking) {
				throw new AssertionError("a zombie pet with a shield should raise it when an enemy comes for it");
			}
			check(singleplayer, server -> !mob(server, ids[1]).isUsingItem(), "a skeleton pet with a bow should never block");

			float shielded = singleplayer.getServer().computeOnServer(server -> lost(server, ids[0], ids[2]));
			if (shielded > 0.01F) {
				throw new AssertionError("the raised shield should stop a frontal hit, lost " + shielded);
			}

			singleplayer.getServer().runOnServer(server -> mob(server, ids[0]).setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY));
			context.waitTicks(5);
			float bare = singleplayer.getServer().computeOnServer(server -> lost(server, ids[0], ids[2]));
			if (bare <= 0.0F) {
				throw new AssertionError("without the shield the same hit should hurt");
			}

			// Shieldbearer at rank 2 sends half of a blocked hit back; vigor opens tier 1 of Resistance.
			singleplayer.getServer().runOnServer(server -> {
				Mob zombie = mob(server, ids[0]);
				zombie.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
				PetLevels.setLevel(zombie, 30);
				for (String node : SHIELDBEARER) {
					if (PetSkills.learn(zombie, node) != PetSkills.LearnResult.LEARNED) {
						throw new AssertionError("could not learn " + node);
					}
				}
			});
			context.waitTicks(10);
			float countered = singleplayer.getServer().computeOnServer(server -> {
				Mob enemy = mob(server, ids[2]);
				enemy.setHealth(enemy.getMaxHealth());
				float before = enemy.getHealth();
				float lost = lost(server, ids[0], ids[2]);
				if (lost > 0.01F) {
					throw new AssertionError("the shield should still stop the hit, lost " + lost);
				}
				return before - enemy.getHealth();
			});
			if (Math.abs(countered - HIT * 0.5F) > 0.01F) {
				throw new AssertionError("Shieldbearer 2 should send back half of the blocked " + HIT + ", sent " + countered);
			}
		}
	}

	/** Health the pet loses to one hit from the enemy, its hurt cooldown cleared first. */
	private static float lost(MinecraftServer server, UUID petId, UUID enemyId) {
		Mob pet = mob(server, petId);
		Mob enemy = mob(server, enemyId);
		pet.setInvulnerableTime(0);
		pet.setHealth(pet.getMaxHealth());
		float before = pet.getHealth();
		pet.hurtServer(player(server).level(), pet.damageSources().mobAttack(enemy), HIT);
		float lost = before - pet.getHealth();
		pet.setHealth(pet.getMaxHealth());
		return lost;
	}

	private static Mob pet(ServerLevel level, ServerPlayer player, EntityType<? extends Mob> type, double xOffset) {
		Mob mob = spawn(level, player, type, xOffset, 3.0);
		Pets.makePet(mob, player);
		Pets.setOrder(mob, PetOrder.STAY);
		return mob;
	}

	private static Mob enemy(ServerLevel level, ServerPlayer player, Mob pet, double xOffset) {
		Mob enemy = spawn(level, player, EntityTypes.VINDICATOR, xOffset, 6.0);
		enemy.setNoAi(true);
		enemy.setTarget(pet);
		return enemy;
	}

	private static Mob spawn(ServerLevel level, ServerPlayer player, EntityType<? extends Mob> type, double xOffset, double zOffset) {
		Mob mob = type.create(level, EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX() + xOffset, player.getY(), player.getZ() + zOffset, 0.0F, 0.0F);
		level.addFreshEntity(mob);
		return mob;
	}

	private static Mob mob(MinecraftServer server, UUID id) {
		return (Mob) player(server).level().getEntity(id);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void check(TestSingleplayerContext singleplayer, ServerCheck check, String message) {
		if (!singleplayer.getServer().computeOnServer(check::test)) {
			throw new AssertionError(message);
		}
	}

	private interface ServerCheck {
		boolean test(MinecraftServer server);
	}
}
