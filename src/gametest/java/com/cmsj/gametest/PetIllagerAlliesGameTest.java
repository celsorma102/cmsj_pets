package com.cmsj.gametest;

import com.cmsj.pet.PetMinions;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.PetStance;
import com.cmsj.pet.Pets;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Vex;

import java.util.List;
import java.util.UUID;

/** Pet illagers fight wild illagers, and summoned vexes keep to their evoker's target. */
public class PetIllagerAlliesGameTest implements FabricClientGameTest {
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
			// Nothing in this test may reach the player: wild illagers, vexes and fangs would kill them before it ends.
			singleplayer.getServer().runCommand("gamemode creative");
			allies();
			summonerTarget();
		}
	}

	private void allies() {
		check(server -> {
			Mob pet = spawn(server, EntityTypes.EVOKER, 0.0, 4.0, true);
			Mob wild = spawn(server, EntityTypes.EVOKER, 6.0, 4.0, false);
			Mob wildPillager = spawn(server, EntityTypes.PILLAGER, -6.0, 4.0, false);
			Mob petVindicator = spawn(server, EntityTypes.VINDICATOR, 0.0, 9.0, true);
			Mob wildVindicator = spawn(server, EntityTypes.VINDICATOR, 3.0, 9.0, false);
			Mob wildAgain = spawn(server, EntityTypes.EVOKER, 9.0, 9.0, false);
			List<Mob> all = List.of(pet, wild, wildPillager, petVindicator, wildVindicator, wildAgain);
			all.forEach(mob -> mob.setNoAi(true));
			boolean result = !pet.isAlliedTo(wild) && !wild.isAlliedTo(pet) && !pet.isAlliedTo(wildPillager)
					&& !petVindicator.isAlliedTo(wildVindicator)
					// Wild illagers are still friends with one another, and a pet with the rest of its team.
					&& wild.isAlliedTo(wildAgain) && pet.isAlliedTo(petVindicator);
			all.forEach(Mob::discard);
			return result;
		}, "a pet illager should not count wild illagers as allies, and the other way round");

		// In practice: a pet evoker aggressive toward a standing wild evoker goes for it.
		UUID[] ids = server(server -> {
			Mob pet = spawn(server, EntityTypes.EVOKER, 0.0, -10.0, true);
			Pets.setStance(pet, PetStance.AGGRESSIVE);
			Pets.setOrder(pet, PetOrder.FOLLOW);
			Mob wild = spawn(server, EntityTypes.EVOKER, 0.0, -4.0, false);
			wild.setNoAi(true);
			return new UUID[]{pet.getUUID(), wild.getUUID()};
		});
		context.waitTicks(80);
		check(server -> mob(server, ids[0]).getTarget() == mob(server, ids[1]) || mob(server, ids[1]).getHealth() < mob(server, ids[1]).getMaxHealth()
				|| !mob(server, ids[1]).isAlive(), "a pet evoker should fight a wild evoker");
	}

	private void summonerTarget() {
		UUID[] ids = server(server -> {
			Mob evoker = spawn(server, EntityTypes.EVOKER, 0.0, 4.0, true);
			evoker.setNoAi(true);
			Mob first = spawn(server, EntityTypes.ZOMBIE, -4.0, 8.0, false);
			Mob second = spawn(server, EntityTypes.ZOMBIE, 4.0, 8.0, false);
			first.setNoAi(true);
			second.setNoAi(true);
			Mob minion = PetMinions.spawn(server.overworld(), EntityTypes.VEX, player(server).getUUID(), evoker.position().add(0.0, 1.5, 0.0), 600, first);
			((Vex) minion).setOwner(evoker);
			evoker.setTarget(first);
			return new UUID[]{evoker.getUUID(), first.getUUID(), second.getUUID(), minion.getUUID()};
		});
		context.waitTicks(20);
		check(server -> mob(server, ids[3]).getTarget() == mob(server, ids[1]), "the vex should go for the mob its evoker is fighting");

		// The first target dies and the evoker moves on: the vex follows.
		singleplayer.getServer().runOnServer(server -> {
			mob(server, ids[1]).discard();
			mob(server, ids[0]).setTarget(mob(server, ids[2]));
		});
		context.waitTicks(30);
		check(server -> mob(server, ids[3]).getTarget() == mob(server, ids[2]), "the vex should switch to the evoker's next target");
	}

	private static Mob spawn(MinecraftServer server, EntityType<? extends Mob> type, double dx, double dz, boolean pet) {
		ServerPlayer player = player(server);
		Mob mob = type.create(player.level(), EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX() + dx, player.getY(), player.getZ() + dz, 180.0F, 0.0F);
		player.level().addFreshEntity(mob);
		if (pet) {
			Pets.makePet(mob, player);
		}
		return mob;
	}

	private static Mob mob(MinecraftServer server, UUID id) {
		return (Mob) server.overworld().getEntity(id);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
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
