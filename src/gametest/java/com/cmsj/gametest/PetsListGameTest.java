package com.cmsj.gametest;

import com.cmsj.client.screen.PetsScreen;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.roster.PetActionPayload;
import com.cmsj.pet.roster.PetActionPayload.Action;
import com.cmsj.pet.roster.PetRecord;
import com.cmsj.pet.roster.PetRoster;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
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

/** The "My pets" screen: listing, storing, summoning, limits, releasing and recalling a far pet. */
public class PetsListGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getServer().runCommand("time set day");
			singleplayer.getServer().runCommand("gamerule spawn_mobs false");
			context.waitTicks(20);

			UUID skeleton = spawnPet(singleplayer, EntityTypes.SKELETON, -2.0, true);
			UUID creeper = spawnPet(singleplayer, EntityTypes.CREEPER, 0.0, false);
			UUID zombie = spawnPet(singleplayer, EntityTypes.ZOMBIE, 2.0, false);
			singleplayer.getServer().runOnServer(server -> {
				Mob pet = PetRoster.findLoaded(server, skeleton);
				pet.setCustomName(Component.literal("Ossinho"));
				pet.setHealth(10.0F);
			});

			send(context, singleplayer, Action.OPEN, PetActionPayload.NONE);
			context.waitForScreen(PetsScreen.class);
			send(context, singleplayer, Action.FAVORITE, creeper);
			context.waitTicks(10);
			context.takeScreenshot("pets_list");

			// Store: the skeleton leaves the world and its record keeps the saved entity.
			send(context, singleplayer, Action.STORE, skeleton);
			context.waitTicks(10);
			check(singleplayer, server -> PetRoster.findLoaded(server, skeleton) == null && record(server, skeleton).stored()
					&& record(server, skeleton).data().isPresent(), "store should remove the skeleton and keep its data");
			context.takeScreenshot("pets_list_after_store");

			// Summon: the same skeleton comes back with its name and equipment.
			send(context, singleplayer, Action.SUMMON, skeleton);
			context.waitTicks(10);
			check(singleplayer, server -> {
				Mob pet = PetRoster.findLoaded(server, skeleton);
				return pet != null && Pets.isPet(pet) && "Ossinho".equals(pet.getCustomName().getString())
						&& pet.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET)
						&& pet.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.BOW)
						&& !record(server, skeleton).stored();
			}, "summon should bring the skeleton back as the same pet, with its equipment");

			// Limits: six in the world. With six out, a stored pet cannot be summoned.
			for (int i = 0; i < 3; i++) {
				spawnPet(singleplayer, EntityTypes.ZOMBIE, 4.0 + i, false);
			}
			send(context, singleplayer, Action.STORE, skeleton);
			context.waitTicks(5);
			spawnPet(singleplayer, EntityTypes.ZOMBIE, -4.0, false);
			context.waitTicks(5);
			check(singleplayer, server -> active(server) == 6, "there should be six active pets");
			send(context, singleplayer, Action.SUMMON, skeleton);
			context.waitTicks(10);
			check(singleplayer, server -> record(server, skeleton).stored() && PetRoster.findLoaded(server, skeleton) == null,
					"a seventh pet must not be summoned");
			context.runOnClient(minecraft -> {
				// Select the stored skeleton so the screenshot shows its details.
				var screen = (PetsScreen) minecraft.gui.screen();
				screen.mouseClicked(new MouseButtonEvent(
						(screen.width - 320) / 2.0 + 30, (screen.height - 236) / 2.0 + 26 + 25 * 6 + 5,
						new MouseButtonInfo(0, 0)), false);
			});
			context.waitTicks(10);
			context.takeScreenshot("pets_list_full");

			// Release: the zombie is a normal mob again and leaves the roster.
			send(context, singleplayer, Action.RELEASE, zombie);
			context.waitTicks(10);
			check(singleplayer, server -> PetRoster.find(player(server), zombie).isEmpty() && active(server) == 5,
					"release should remove the zombie from the roster");
			// Truce: for 10 seconds the released zombie leaves its former owner alone.
			singleplayer.getServer().runOnServer(server -> player(server).setHealth(player(server).getMaxHealth()));
			context.waitTicks(100);
			check(singleplayer, server -> player(server).getHealth() == player(server).getMaxHealth()
					&& wildZombies(server).stream().allMatch(mob -> mob.getTarget() != player(server) && mob.hasAttached(PetAttachments.TRUCE)),
					"the released zombie should not attack its former owner during the truce");
			// After that it is a normal hostile zombie again: remove it before it kills the player.
			singleplayer.getServer().runOnServer(server -> wildZombies(server).forEach(Mob::discard));

			// Recall from far away: the creeper is left 400 blocks away, out of the loaded area.
			singleplayer.getServer().runOnServer(server -> {
				Mob pet = PetRoster.findLoaded(server, creeper);
				Pets.setOrder(pet, PetOrder.STAY);
				pet.teleportTo(pet.getX() + 400.0, 120.0, pet.getZ());
			});
			context.waitTicks(200);
			boolean unloaded = singleplayer.getServer().computeOnServer(server -> PetRoster.findLoaded(server, creeper) == null);
			send(context, singleplayer, Action.RECALL, creeper);
			context.waitTicks(120);
			check(singleplayer, server -> {
				Mob pet = PetRoster.findLoaded(server, creeper);
				return pet != null && pet.distanceTo(player(server)) < 6.0;
			}, "recall should bring the far creeper back (it was " + (unloaded ? "unloaded" : "still loaded") + ")");
			check(singleplayer, server -> server.overworld().getForceLoadedChunks().isEmpty(), "no chunk should stay force-loaded");
			context.waitTicks(10);
			context.takeScreenshot("pets_list_end");
		}
	}

	private static void send(ClientGameTestContext context, TestSingleplayerContext singleplayer, Action action, UUID pet) {
		context.runOnClient(minecraft -> ClientPlayNetworking.send(new PetActionPayload(action, pet)));
		singleplayer.getConnection().waitForServerboundPackets();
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

	private static List<Mob> wildZombies(MinecraftServer server) {
		return player(server).level().getEntitiesOfClass(Mob.class, player(server).getBoundingBox().inflate(16),
				mob -> mob.getType() == EntityTypes.ZOMBIE && !Pets.isPet(mob));
	}

	private static PetRecord record(MinecraftServer server, UUID id) {
		return PetRoster.find(player(server), id).orElseThrow(() -> new AssertionError("No record for " + id));
	}

	private static int active(MinecraftServer server) {
		return PetRoster.activeCount(player(server));
	}

	private static UUID spawnPet(TestSingleplayerContext singleplayer, EntityType<? extends Mob> type, double xOffset, boolean equip) {
		return singleplayer.getServer().computeOnServer(server -> {
			ServerPlayer player = player(server);
			ServerLevel level = player.level();
			Mob mob = type.create(level, EntitySpawnReason.COMMAND);
			mob.snapTo(player.getX() + xOffset, player.getY(), player.getZ() + 4.0, 180.0F, 0.0F);
			if (equip) {
				mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
				mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
			}
			level.addFreshEntity(mob);
			Pets.makePet(mob, player);
			Pets.setOrder(mob, PetOrder.STAY);
			return mob.getUUID();
		});
	}
}
