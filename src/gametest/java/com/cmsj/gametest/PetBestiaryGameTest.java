package com.cmsj.gametest;

import com.cmsj.client.ClientBestiary;
import com.cmsj.client.screen.BestiaryScreen;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.bestiary.BestiaryEntry;
import com.cmsj.pet.bestiary.BestiaryEntry.Capture;
import com.cmsj.pet.bestiary.PetBestiary;
import com.cmsj.pet.roster.PetActionPayload;
import com.cmsj.pet.roster.PetActionPayload.Action;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;

import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/** The bestiary: pages unlock only by defeating a mob of the kind, by the player or one of their pets. */
public class PetBestiaryGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getServer().runCommand("time set day");
			singleplayer.getServer().runCommand("gamerule spawn_mobs false");
			context.waitTicks(20);

			check(singleplayer, server -> PetBestiary.known(player(server)).isEmpty(), "a new player should know no page");
			int capturable = singleplayer.getServer().computeOnServer(server ->
					{
				int count = 0;
				for (var ignored : BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(Pets.CAPTURABLE)) {
					count++;
				}
				return count;
			});

			// Opening: every capturable mob is listed, all locked.
			open(context, singleplayer);
			context.waitForScreen(BestiaryScreen.class);
			checkClient(context, () -> ClientBestiary.entries().size() == capturable && ClientBestiary.unlocked() == 0,
					"the bestiary should list every capturable mob, all locked");
			context.takeScreenshot("bestiary_locked");

			// The player defeats a zombie: its page unlocks.
			singleplayer.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				Mob zombie = spawn(player, EntityTypes.ZOMBIE);
				zombie.hurtServer(player.level(), player.level().damageSources().playerAttack(player), 1000.0F);
			});
			context.waitTicks(2);
			check(singleplayer, server -> PetBestiary.knows(player(server), EntityTypes.ZOMBIE), "killing a zombie should unlock its page");

			// A pet defeats a creeper: the page goes to its owner.
			singleplayer.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				Mob pet = spawn(player, EntityTypes.SKELETON);
				Pets.makePet(pet, player);
				Pets.setOrder(pet, PetOrder.STAY);
				Mob creeper = spawn(player, EntityTypes.CREEPER);
				creeper.hurtServer(player.level(), player.level().damageSources().mobAttack(pet), 1000.0F);
			});
			context.waitTicks(2);
			check(singleplayer, server -> PetBestiary.knows(player(server), EntityTypes.CREEPER), "a pet's kill should unlock the page for its owner");

			// Capturing is not defeating, and neither is a death nobody caused.
			singleplayer.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				Pets.makePet(spawn(player, EntityTypes.COW), player);
				Mob spider = spawn(player, EntityTypes.SPIDER);
				spider.hurtServer(player.level(), player.level().damageSources().generic(), 1000.0F);
			});
			context.waitTicks(2);
			check(singleplayer, server -> !PetBestiary.knows(player(server), EntityTypes.COW)
					&& !PetBestiary.knows(player(server), EntityTypes.SPIDER)
					&& !PetBestiary.knows(player(server), EntityTypes.SKELETON), "only defeats should unlock pages");

			// A mob that takes no collar gets no page.
			singleplayer.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				Mob villager = spawn(player, EntityTypes.VILLAGER);
				villager.hurtServer(player.level(), player.level().damageSources().playerAttack(player), 1000.0F);
			});
			context.waitTicks(2);
			check(singleplayer, server -> PetBestiary.known(player(server)).size() == 2, "a villager should not add a page");

			// The pages are saved on the player and kept on death.
			check(singleplayer, server -> player(server).getAttachedOrElse(PetAttachments.BESTIARY, java.util.List.of()).size() == 2
					&& PetAttachments.BESTIARY.copyOnDeath(), "the pages should be saved and kept on death");

			// Capture rules on the pages.
			Map<EntityType<?>, Capture> rules = Map.of(EntityTypes.ZOMBIE, Capture.WEAKENED, EntityTypes.COW, Capture.BABY,
					EntityTypes.CAT, Capture.BABY_OR_TAMED, EntityTypes.PARROT, Capture.TAMED, EntityTypes.HORSE, Capture.TAMED,
					EntityTypes.CAMEL, Capture.ANY, EntityTypes.IRON_GOLEM, Capture.PLAYER_BUILT, EntityTypes.SKELETON_HORSE, Capture.TRAP);
			for (var rule : rules.entrySet()) {
				check(singleplayer, server -> PetBestiary.capture(player(server).level(), rule.getKey()) == rule.getValue(),
						rule.getKey() + " should be captured as " + rule.getValue());
			}

			// Reopened, the screen shows the two pages and the skeleton's uniques.
			context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
			open(context, singleplayer);
			context.waitForScreen(BestiaryScreen.class);
			context.waitTicks(5);
			checkClient(context, () -> ClientBestiary.unlocked() == 2
					&& entry(e -> e.type() == EntityTypes.ZOMBIE).unlocked() && !entry(e -> e.type() == EntityTypes.COW).unlocked(),
					"the reopened bestiary should show the zombie and creeper pages");
			checkClient(context, () -> BestiaryScreen.uniques(EntityTypes.SKELETON).size() == 3
					&& BestiaryScreen.uniques(EntityTypes.RAVAGER).size() == 3, "pages should show the 3 unique skills");
			context.takeScreenshot("bestiary_unlocked");
		}
	}

	private static BestiaryEntry entry(Predicate<BestiaryEntry> test) {
		return ClientBestiary.entries().stream().filter(test).findFirst().orElseThrow();
	}

	private static void open(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		context.runOnClient(minecraft -> ClientPlayNetworking.send(PetActionPayload.of(Action.BESTIARY)));
		singleplayer.getConnection().waitForServerboundPackets();
	}

	private static Mob spawn(ServerPlayer player, EntityType<? extends Mob> type) {
		ServerLevel level = player.level();
		Mob mob = type.create(level, EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX(), player.getY(), player.getZ() + 4.0, 180.0F, 0.0F);
		level.addFreshEntity(mob);
		return mob;
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private interface ServerCheck {
		boolean test(MinecraftServer server);
	}

	private interface ClientCheck {
		boolean test();
	}

	private static void check(TestSingleplayerContext singleplayer, ServerCheck check, String message) {
		if (!singleplayer.getServer().computeOnServer(check::test)) {
			throw new AssertionError(message);
		}
	}

	private static void checkClient(ClientGameTestContext context, ClientCheck check, String message) {
		if (!context.computeOnClient(minecraft -> check.test())) {
			throw new AssertionError(message);
		}
	}
}
