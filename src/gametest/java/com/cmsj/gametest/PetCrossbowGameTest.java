package com.cmsj.gametest;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.Pets;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.UUID;

/**
 * A pet skeleton with a crossbow loads and shoots it like a pillager, Multishot included; with a bow it goes back to
 * its bow attack.
 */
public class PetCrossbowGameTest implements FabricClientGameTest {
	private static final float VICTIM_HEALTH = 200.0F;
	private static final int MULTISHOT_ARROWS = 3;
	private static final int MAX_WAIT_TICKS = 300;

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
				Mob skeleton = spawn(level, player, EntityTypes.SKELETON, 0.0, 3.0);
				Pets.makePet(skeleton, player);
				ItemStack crossbow = new ItemStack(Items.CROSSBOW);
				crossbow.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.MULTISHOT), 1);
				skeleton.setItemSlot(EquipmentSlot.MAINHAND, crossbow);

				Mob victim = spawn(level, player, EntityTypes.VINDICATOR, 0.0, 12.0);
				victim.setNoAi(true);
				victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(VICTIM_HEALTH);
				victim.setHealth(VICTIM_HEALTH);
				return new UUID[]{skeleton.getUUID(), victim.getUUID()};
			});

			check(singleplayer, server -> has(mob(server, ids[0]), RangedCrossbowAttackGoal.class)
					&& !has(mob(server, ids[0]), MeleeAttackGoal.class) && !has(mob(server, ids[0]), RangedBowAttackGoal.class),
					"a pet skeleton with a crossbow should use the crossbow attack, not melee or the bow");

			// Count the arrows the tick they leave the crossbow: one that hits is gone right after.
			int fired = 0;
			for (int tick = 0; tick < MAX_WAIT_TICKS && fired == 0; tick++) {
				singleplayer.getServer().runOnServer(server -> mob(server, ids[0]).setTarget((LivingEntity) mob(server, ids[1])));
				context.waitTicks(1);
				fired = singleplayer.getServer().computeOnServer(server -> arrows(server, ids[0]));
			}
			if (fired < MULTISHOT_ARROWS) {
				throw new AssertionError("a Multishot crossbow should fire " + MULTISHOT_ARROWS + " arrows at once, fired " + fired);
			}
			// Arrows can miss at this range: give it a few more shots to land one.
			boolean hit = false;
			for (int tick = 0; tick < MAX_WAIT_TICKS && !hit; tick += 10) {
				singleplayer.getServer().runOnServer(server -> mob(server, ids[0]).setTarget((LivingEntity) mob(server, ids[1])));
				context.waitTicks(10);
				hit = singleplayer.getServer().computeOnServer(server -> mob(server, ids[1]).getHealth() < VICTIM_HEALTH);
			}
			if (!hit) {
				throw new AssertionError("the crossbow arrows should hit the target");
			}

			singleplayer.getServer().runOnServer(server -> mob(server, ids[0]).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW)));
			context.waitTicks(2);
			check(singleplayer, server -> has(mob(server, ids[0]), RangedBowAttackGoal.class) && !has(mob(server, ids[0]), RangedCrossbowAttackGoal.class),
					"back to a bow, the pet skeleton should use its bow attack again");
		}
	}

	private static boolean has(Mob mob, Class<? extends Goal> type) {
		return ((MobAccessor) mob).cmsj$getGoalSelector().getAvailableGoals().stream().anyMatch(wrapped -> type.isInstance(wrapped.getGoal()));
	}

	private static int arrows(MinecraftServer server, UUID shooterId) {
		Mob shooter = mob(server, shooterId);
		return shooter.level().getEntitiesOfClass(AbstractArrow.class, shooter.getBoundingBox().inflate(40.0), arrow -> arrow.getOwner() == shooter).size();
	}

	private static Mob spawn(ServerLevel level, ServerPlayer player, EntityType<? extends Mob> type, double xOffset, double zOffset) {
		Mob mob = type.create(level, EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX() + xOffset, player.getY(), player.getZ() + zOffset, 180.0F, 0.0F);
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
