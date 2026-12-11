package com.cmsj.gametest;

import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.level.PetProfiles;
import com.cmsj.pet.roster.PetRoster;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;

import java.util.UUID;

/** /pets level and /pets xp: they act on the pet the player looks at, or the mount they ride. */
public class PetCommandsGameTest implements FabricClientGameTest {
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

			// The player faces +z; the pet stands 3 blocks ahead.
			singleplayer.getServer().runCommand("tp @p ~ ~ ~ 0 0");
			context.waitTicks(2);
			UUID zombie = server(server -> {
				ServerPlayer player = player(server);
				Mob mob = EntityTypes.ZOMBIE.create(player.level(), EntitySpawnReason.COMMAND);
				mob.snapTo(player.getX(), player.getY(), player.getZ() + 3.0, 180.0F, 0.0F);
				mob.setNoAi(true);
				player.level().addFreshEntity(mob);
				Pets.makePet(mob, player);
				Pets.setOrder(mob, PetOrder.STAY);
				return mob.getUUID();
			});
			int max = PetProfiles.get(EntityTypes.ZOMBIE).maxLevel();

			singleplayer.getServer().runCommand("pets level @p 10");
			check(server -> Pets.get(mob(server, zombie)).level() == 10 && Pets.get(mob(server, zombie)).xp() == 0.0F,
					"/pets level should set the level of the pet being looked at");

			singleplayer.getServer().runCommand("pets xp @p 5");
			check(server -> {
				var data = Pets.get(mob(server, zombie));
				return data.level() > 10 || data.xp() > 0.0F;
			}, "/pets xp should give experience");

			singleplayer.getServer().runCommand("pets xp @p 100000");
			check(server -> Pets.get(mob(server, zombie)).level() == max, "a lot of xp should level the pet up to its maximum");

			// Going down returns the skill points.
			server(server -> {
				Mob mob = mob(server, zombie);
				mob.setAttached(com.cmsj.pet.PetAttachments.PET, Pets.get(mob).withSkills(java.util.Map.of("strength", 5)));
				return null;
			});
			singleplayer.getServer().runCommand("pets level @p 3");
			check(server -> Pets.get(mob(server, zombie)).level() == 3 && Pets.get(mob(server, zombie)).skills().isEmpty(),
					"lowering the level should give the skill points back");

			singleplayer.getServer().runCommand("pets level @p 100");
			check(server -> Pets.get(mob(server, zombie)).level() == max, "the level stays within the mob's maximum");

			// Looking away from every pet changes nothing.
			singleplayer.getServer().runCommand("tp @p ~ ~ ~ 180 0");
			context.waitTicks(2);
			singleplayer.getServer().runCommand("pets level @p 7");
			check(server -> Pets.get(mob(server, zombie)).level() == max, "with no pet in sight the command should do nothing");
			check(server -> PetRoster.findLoaded(server, zombie) != null, "the pet should still be there");
		}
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
