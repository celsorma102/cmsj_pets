package com.cmsj.gametest;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.goal.PetFleeGoal;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;

import java.util.UUID;

/** Sustenance pets run from mobs that target them, and go back to their spot when told to stay. */
public class PetFleeGameTest implements FabricClientGameTest {
	private TestSingleplayerContext singleplayer;
	private ClientGameTestContext context;

	@Override
	public void runTest(ClientGameTestContext context) {
		this.context = context;
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			this.singleplayer = singleplayer;
			singleplayer.getServer().runCommand("time set day");
			singleplayer.getServer().runCommand("gamerule spawn_mobs false");
			context.waitTicks(20);

			check(server -> hasFlee(spawn(server, EntityTypes.CHICKEN, 0.0, 6.0, true)) && !hasFlee(spawn(server, EntityTypes.HORSE, 6.0, 6.0, true))
					&& !hasFlee(spawn(server, EntityTypes.ZOMBIE, -6.0, 6.0, true)),
					"only sustenance pets should get the flee goal");

			UUID[] ids = server(server -> {
				Mob chicken = spawn(server, EntityTypes.CHICKEN, 0.0, 10.0, true);
				Mob zombie = spawn(server, EntityTypes.ZOMBIE, -3.0, 10.0, false);
				zombie.setNoAi(true);
				return new UUID[]{chicken.getUUID(), zombie.getUUID()};
			});
			context.waitTicks(5);
			double[] home = server(server -> new double[]{mob(server, ids[0]).getX(), mob(server, ids[0]).getZ()});

			// A zombie nearby that is not after it changes nothing.
			context.waitTicks(40);
			check(server -> distance(mob(server, ids[0]), home) < 1.0, "a pet should not flee from a mob that is not targeting it");

			// Once the zombie targets it, the chicken runs, even though it was told to stay.
			double before = server(server -> (double) mob(server, ids[0]).distanceTo(mob(server, ids[1])));
			singleplayer.getServer().runOnServer(server -> mob(server, ids[1]).setTarget(mob(server, ids[0])));
			context.waitTicks(40);
			check(server -> mob(server, ids[0]).distanceTo(mob(server, ids[1])) > before + 4.0,
					"the pet should run from the mob targeting it");

			// With the hunter gone, it goes back to where it was told to stay.
			singleplayer.getServer().runOnServer(server -> mob(server, ids[1]).discard());
			context.waitTicks(200);
			check(server -> distance(mob(server, ids[0]), home) < 3.0, "a staying pet should return to its spot");
		}
	}

	private static boolean hasFlee(Mob mob) {
		return ((MobAccessor) mob).cmsj$getGoalSelector().getAvailableGoals().stream().anyMatch(goal -> goal.getGoal() instanceof PetFleeGoal);
	}

	private static double distance(Mob mob, double[] spot) {
		return Math.hypot(mob.getX() - spot[0], mob.getZ() - spot[1]);
	}

	private static Mob spawn(MinecraftServer server, EntityType<? extends Mob> type, double dx, double dz, boolean pet) {
		ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
		Mob mob = type.create(player.level(), EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX() + dx, player.getY(), player.getZ() + dz, 180.0F, 0.0F);
		player.level().addFreshEntity(mob);
		if (pet) {
			Pets.makePet(mob, player);
			Pets.setOrder(mob, PetOrder.STAY);
		}
		return mob;
	}

	private static Mob mob(MinecraftServer server, UUID id) {
		return (Mob) server.overworld().getEntity(id);
	}

	private <T> T server(java.util.function.Function<MinecraftServer, T> action) {
		return singleplayer.getServer().computeOnServer(action::apply);
	}

	private void check(java.util.function.Predicate<MinecraftServer> check, String message) {
		if (!singleplayer.getServer().computeOnServer(check::test)) {
			throw new AssertionError(message);
		}
	}
}
