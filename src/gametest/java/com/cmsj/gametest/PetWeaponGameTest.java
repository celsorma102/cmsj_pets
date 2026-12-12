package com.cmsj.gametest;

import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.UUID;

/**
 * A weapon in a pet's hand adds its whole damage: the level-1 cut only halves the mob's own base damage.
 * A level-1 zombie pet hits for 1.5 (half of 3); with an iron sword (+5) it hits for 6.5.
 */
public class PetWeaponGameTest implements FabricClientGameTest {
	private static final double ZOMBIE_LEVEL_1 = 1.5;
	private static final double IRON_SWORD = 5.0;
	private static final double EPSILON = 0.01;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getServer().runCommand("time set day");
			singleplayer.getServer().runCommand("gamerule spawn_mobs false");
			context.waitTicks(20);

			UUID id = singleplayer.getServer().computeOnServer(server -> {
				ServerPlayer player = player(server);
				Mob zombie = spawn(player.level(), player, EntityTypes.ZOMBIE, 0.0);
				Pets.makePet(zombie, player);
				Pets.setOrder(zombie, PetOrder.STAY);
				zombie.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
				return zombie.getUUID();
			});
			context.waitTicks(2);
			double[] bare = measure(singleplayer, id, -2.0);

			// Vanilla applies a held item's modifiers on the mob's next tick.
			singleplayer.getServer().runOnServer(server -> pet(server, id).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD)));
			context.waitTicks(2);
			double[] armed = measure(singleplayer, id, 2.0);

			String numbers = "bare attribute " + bare[0] + ", hit " + bare[1] + "; with iron sword attribute " + armed[0] + ", hit " + armed[1];
			String problem = null;
			if (Math.abs(bare[0] - ZOMBIE_LEVEL_1) > EPSILON || Math.abs(bare[1] - ZOMBIE_LEVEL_1) > EPSILON) {
				problem = "a level 1 zombie pet should hit for " + ZOMBIE_LEVEL_1 + ": " + numbers;
			} else if (Math.abs(armed[0] - (ZOMBIE_LEVEL_1 + IRON_SWORD)) > EPSILON || Math.abs(armed[1] - armed[0]) > EPSILON) {
				problem = "the iron sword should add its whole +" + IRON_SWORD + ": " + numbers;
			}
			if (problem != null) {
				throw new AssertionError(problem);
			}
		}
	}

	/** The pet's attack damage attribute and the health a fresh pig loses to one of its hits. */
	private static double[] measure(TestSingleplayerContext singleplayer, UUID id, double xOffset) {
		return singleplayer.getServer().computeOnServer(server -> {
			ServerPlayer player = player(server);
			Mob pet = pet(server, id);
			return new double[]{pet.getAttributeValue(Attributes.ATTACK_DAMAGE), hit(player.level(), player, pet, xOffset)};
		});
	}

	private static Mob pet(MinecraftServer server, UUID id) {
		return (Mob) player(server).level().getEntity(id);
	}

	/** Health a fresh pig loses to one hit of the pet. */
	private static float hit(ServerLevel level, ServerPlayer player, Mob pet, double xOffset) {
		Mob pig = spawn(level, player, EntityTypes.PIG, xOffset);
		pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
		pig.setHealth(100.0F);
		pet.doHurtTarget(level, pig);
		float lost = 100.0F - pig.getHealth();
		pig.discard();
		return lost;
	}

	private static Mob spawn(ServerLevel level, ServerPlayer player, EntityType<? extends Mob> type, double xOffset) {
		Mob mob = type.create(level, EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX() + xOffset, player.getY(), player.getZ() + 3.0, 180.0F, 0.0F);
		level.addFreshEntity(mob);
		return mob;
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
