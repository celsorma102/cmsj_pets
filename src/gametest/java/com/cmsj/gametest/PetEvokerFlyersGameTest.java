package com.cmsj.gametest;

import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.goal.PetFollowOwnerGoal;
import com.cmsj.pet.kind.combat.EvokerKind;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.skill.SkillTrees;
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

import java.util.Map;
import java.util.UUID;

/** The evoker's spectral blades, summoned vexes staying at level 1, and the longer leash of flying pets. */
public class PetEvokerFlyersGameTest implements FabricClientGameTest {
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
			vexes();
			flyers();
		}
	}

	private void vexes() {
		check(server -> SkillTrees.get("evoker").node("vex_power") != null
				&& SkillTrees.get("evoker").node("vex_power").tier() == 1, "the evoker tree should have Spectral Blades");
		check(server -> {
			ServerPlayer player = player(server);
			Mob evoker = spawn(server, EntityTypes.EVOKER, 0.0, 4.0, true);
			evoker.setAttached(PetAttachments.PET, Pets.get(evoker).withSkills(Map.of("vex_power", 3)));
			Mob minion = PetMinions.spawn(player.level(), EntityTypes.VEX, player.getUUID(), evoker.position().add(1.0, 1.0, 0.0), 600, null);
			if (!(minion instanceof Vex vex)) {
				return false;
			}
			vex.setOwner(evoker);
			float boosted = EvokerKind.vexPower(vex, 10.0F);
			Mob stray = spawn(server, EntityTypes.VEX, 3.0, 4.0, false);
			return Math.abs(boosted - 16.0F) < 0.01F && EvokerKind.vexPower(stray, 10.0F) == 10.0F;
		}, "Spectral Blades 3 should give the evoker's vexes +60% and nobody else's");

		// Summoned vexes never level up, so the owner is not told about each one.
		check(server -> {
			ServerPlayer player = player(server);
			Mob minion = PetMinions.spawn(player.level(), EntityTypes.VEX, player.getUUID(), player.position().add(0.0, 1.0, 3.0), 600, null);
			PetLevels.addXp(minion, 100000.0F);
			return Pets.get(minion).level() == 1 && Pets.get(minion).xp() == 0.0F;
		}, "a summoned vex should stay at level 1");
	}

	private void flyers() {
		// The vexes and blazes of the parts above would draw the bee away while it is on its way.
		server(server -> {
			server.overworld().getEntitiesOfClass(Mob.class, player(server).getBoundingBox().inflate(64.0)).forEach(Mob::discard);
			return null;
		});
		context.waitTicks(2);

		check(server -> {
			Mob zombie = spawn(server, EntityTypes.ZOMBIE, -5.0, 4.0, false);
			return PetFollowOwnerGoal.flies(spawn(server, EntityTypes.BEE, 0.0, 6.0, false)) && PetFollowOwnerGoal.flies(spawn(server, EntityTypes.ALLAY, 1.0, 6.0, false))
					&& PetFollowOwnerGoal.flies(spawn(server, EntityTypes.BLAZE, 2.0, 6.0, false)) && !PetFollowOwnerGoal.flies(zombie)
					&& PetFollowOwnerGoal.teleportDistance(zombie) == 16.0 && PetFollowOwnerGoal.teleportDistance(spawn(server, EntityTypes.BEE, 3.0, 6.0, false)) == 32.0;
		}, "bees, allays and blazes should be fliers with twice the leash");

		// 25 blocks away: a walker is brought to the owner at once, a flier flies there.
		UUID[] ids = server(server -> {
			Mob chicken = spawn(server, EntityTypes.CHICKEN, 0.0, 25.0, true);
			Mob bee = spawn(server, EntityTypes.BEE, 6.0, 25.0, true);
			chicken.setNoAi(false);
			Pets.setOrder(chicken, PetOrder.FOLLOW);
			Pets.setOrder(bee, PetOrder.FOLLOW);
			return new UUID[]{chicken.getUUID(), bee.getUUID()};
		});
		context.waitTicks(14);
		check(server -> mob(server, ids[0]).distanceTo(player(server)) < 8.0, "a walking pet 25 blocks away should be brought to the owner");
		check(server -> mob(server, ids[1]).distanceTo(player(server)) > 14.0, "a flying pet 25 blocks away should fly, not teleport");
		context.waitTicks(200);
		check(server -> mob(server, ids[1]).distanceTo(player(server)) < 14.0, "the flying pet should get there");
	}

	private static Mob spawn(MinecraftServer server, EntityType<? extends Mob> type, double dx, double dz, boolean pet) {
		ServerPlayer player = player(server);
		Mob mob = type.create(player.level(), EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX() + dx, player.getY() + (type == EntityTypes.BEE ? 2.0 : 0.0), player.getZ() + dz, 180.0F, 0.0F);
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
