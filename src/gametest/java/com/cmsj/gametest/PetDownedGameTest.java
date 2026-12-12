package com.cmsj.gametest;

import com.cmsj.client.screen.PetsScreen;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.roster.PetActionPayload;
import com.cmsj.pet.roster.PetKeeper;
import com.cmsj.pet.roster.PetRecord;
import com.cmsj.pet.roster.PetRoster;
import com.cmsj.pet.skill.PetSkills;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;

import java.util.UUID;

/**
 * Downed pets: going down instead of dying, no damage or targeting while down, revive by crouching, an interrupted
 * revive, knock out after the timer with the recovery cooldown, undying skills and {@code /kill}.
 */
public class PetDownedGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getServer().runCommand("time set day");
			singleplayer.getServer().runCommand("gamerule spawn_mobs false");
			context.waitTicks(20);

			UUID zombie = spawnPet(singleplayer, 0.0);
			context.getInput().lookAt(0.0F, 40.0F); // at the pet, 2 blocks south

			// 1. A lethal hit puts the pet down instead of killing it.
			lethalHit(context, singleplayer, zombie);
			check(singleplayer, server -> PetDowned.isDowned(pet(server, zombie)) && pet(server, zombie).isAlive()
					&& pet(server, zombie).getHealth() == 1.0F, "a lethal hit should put the pet down with 1 health");

			// 2. Downed: no damage, no targeting, can't be stored.
			singleplayer.getServer().runOnServer(server -> {
				Mob pet = pet(server, zombie);
				ServerLevel level = (ServerLevel) pet.level();
				pet.hurtServer(level, level.damageSources().generic(), 5.0F);
			});
			check(singleplayer, server -> pet(server, zombie).getHealth() == 1.0F, "a downed pet takes no damage");
			check(singleplayer, server -> {
				ServerPlayer player = player(server);
				Mob wild = EntityTypes.ZOMBIE.create(player.level(), EntitySpawnReason.COMMAND);
				wild.snapTo(player.getX() + 4, player.getY(), player.getZ() + 4, 0.0F, 0.0F);
				boolean attacks = wild.canAttack(pet(server, zombie));
				wild.discard();
				return !attacks;
			}, "monsters should not target a downed pet");
			singleplayer.getServer().runOnServer(server -> PetKeeper.store(player(server), zombie));
			check(singleplayer, server -> PetRoster.findLoaded(server, zombie) != null, "a downed pet can't be stored");

			context.waitTicks(10);
			context.takeScreenshot("pet_downed");

			// 3. Crouching next to it for a moment, then stepping back: the revive is interrupted.
			context.getInput().holdKey(options -> options.keyShift);
			context.waitTicks(60);
			check(singleplayer, server -> PetDowned.reviveProgress(pet(server, zombie)) > 40, "crouching should revive the pet");
			context.takeScreenshot("pet_reviving");
			context.getInput().releaseKey(options -> options.keyShift);
			context.waitTicks(5);
			check(singleplayer, server -> PetDowned.isDowned(pet(server, zombie)) && PetDowned.reviveProgress(pet(server, zombie)) == 0,
					"standing up should reset the revive");

			// 4. Crouching for the full 10 s revives it with 30% health.
			context.getInput().holdKey(options -> options.keyShift);
			context.waitTicks(PetDowned.reviveTicks() + 10);
			context.getInput().releaseKey(options -> options.keyShift);
			check(singleplayer, server -> !PetDowned.isDowned(pet(server, zombie))
							&& Math.abs(pet(server, zombie).getHealth() - pet(server, zombie).getMaxHealth() * PetDowned.REVIVED_HEALTH) < 0.01F,
					"10 s of crouching should revive the pet with 30% health");

			// 5. Nobody helps: knocked out, stored and recovering; it can't be summoned until it recovers.
			lethalHit(context, singleplayer, zombie);
			singleplayer.getServer().runOnServer(server -> pet(server, zombie).setAttached(PetAttachments.DOWNED, 5));
			context.waitTicks(20);
			check(singleplayer, server -> {
				PetRecord record = PetRoster.find(player(server), zombie).orElseThrow();
				return record.stored() && record.recoverAt() > server.overworld().getGameTime() && PetRoster.findLoaded(server, zombie) == null;
			}, "after the timer the pet should be stored and recovering");
			context.runOnClient(minecraft -> ClientPlayNetworking.send(PetActionPayload.of(PetActionPayload.Action.OPEN)));
			context.waitForScreen(PetsScreen.class);
			context.waitTicks(10);
			context.takeScreenshot("pet_recovering_list");
			context.setScreen(() -> null);

			singleplayer.getServer().runOnServer(server -> PetKeeper.summon(player(server), zombie));
			check(singleplayer, server -> PetRoster.findLoaded(server, zombie) == null, "a recovering pet can't be summoned");
			singleplayer.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				PetRoster.put(player, PetRoster.find(player, zombie).orElseThrow().withRecoverAt(0L));
				PetKeeper.summon(player, zombie);
			});
			check(singleplayer, server -> PetRoster.findLoaded(server, zombie) != null, "a recovered pet can be summoned");

			// 6. Undead (the undying skill) keeps it standing instead of going down.
			singleplayer.getServer().runOnServer(server -> {
				Mob pet = pet(server, zombie);
				PetLevels.setLevel(pet, 30);
				for (String node : new String[]{"vigor", "vigor", "vigor", "vigor", "vigor", "armor", "armor", "armor", "armor",
						"regeneration", "undead"}) {
					if (PetSkills.learn(pet, node) != PetSkills.LearnResult.LEARNED) {
						throw new AssertionError("could not learn " + node);
					}
				}
			});
			lethalHit(context, singleplayer, zombie);
			check(singleplayer, server -> !PetDowned.isDowned(pet(server, zombie)) && pet(server, zombie).getHealth() > 1.0F,
					"undead (undying) should keep the pet standing");

			// 7. Without the skill (on cooldown now) it goes down again, and /kill still kills for good.
			lethalHit(context, singleplayer, zombie);
			check(singleplayer, server -> PetDowned.isDowned(pet(server, zombie)), "with undead on cooldown the pet goes down");
			singleplayer.getServer().runOnServer(server -> pet(server, zombie).kill((ServerLevel) pet(server, zombie).level()));
			context.waitTicks(5);
			check(singleplayer, server -> PetRoster.findLoaded(server, zombie) == null && PetRoster.find(player(server), zombie).isEmpty(),
					"/kill should kill the pet and remove it from the roster");
		}
	}

	private static void lethalHit(ClientGameTestContext context, TestSingleplayerContext singleplayer, UUID id) {
		context.waitTicks(25); // hurt cooldown
		singleplayer.getServer().runOnServer(server -> {
			Mob pet = pet(server, id);
			ServerLevel level = (ServerLevel) pet.level();
			pet.hurtServer(level, level.damageSources().generic(), 1000.0F);
		});
	}

	private interface ServerCheck {
		boolean test(MinecraftServer server);
	}

	private static void check(TestSingleplayerContext singleplayer, ServerCheck check, String message) {
		if (!singleplayer.getServer().computeOnServer(check::test)) {
			throw new AssertionError(message);
		}
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static Mob pet(MinecraftServer server, UUID id) {
		Mob pet = PetRoster.findLoaded(server, id);
		if (pet == null) {
			throw new AssertionError("Pet " + id + " is not loaded");
		}
		return pet;
	}

	private static UUID spawnPet(TestSingleplayerContext singleplayer, double xOffset) {
		return singleplayer.getServer().computeOnServer(server -> {
			ServerPlayer player = player(server);
			Mob mob = EntityTypes.SKELETON.create(player.level(), EntitySpawnReason.COMMAND);
			mob.snapTo(player.getX() + xOffset, player.getY(), player.getZ() + 2.0, 90.0F, 0.0F);
			player.level().addFreshEntity(mob);
			Pets.makePet(mob, player);
			Pets.setOrder(mob, PetOrder.STAY);
			return mob.getUUID();
		});
	}
}
