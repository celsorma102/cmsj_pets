package com.cmsj.gametest;

import com.cmsj.item.ModItems;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.roster.PetRoster;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** Mounts earn experience by carrying their owner and from what the owner kills in the saddle; dying mobs refuse a collar. */
public class PetMountXpGameTest implements FabricClientGameTest {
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
			dyingCapture();
			travel();
		}
	}

	private void dyingCapture() {
		check(server -> {
			ServerPlayer player = player(server);
			Mob zombie = spawn(player, EntityTypes.ZOMBIE, 3.0);
			zombie.hurtServer(player.level(), player.level().damageSources().playerAttack(player), 1000.0F);
			boolean dying = zombie.isDeadOrDying() && !zombie.isRemoved();
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.IRON_COLLAR, 1));
			UseEntityCallback.EVENT.invoker().interact(player, player.level(), InteractionHand.MAIN_HAND, zombie, null);
			boolean refused = !Pets.isPet(zombie) && PetRoster.find(player, zombie.getUUID()).isEmpty()
					&& player.getMainHandItem().getCount() == 1;
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			return dying && refused;
		}, "a dying mob should refuse the collar and keep the collar in hand");
	}

	private void travel() {
		UUID horse = singleplayer.getServer().computeOnServer(server -> {
			ServerPlayer player = player(server);
			AbstractHorse mount = (AbstractHorse) spawn(player, EntityTypes.HORSE, 2.0);
			mount.setTamed(true);
			Pets.makePet(mount, player);
			Pets.setOrder(mount, PetOrder.STAY);
			player.startRiding(mount, true, false);
			return mount.getUUID();
		});
		context.waitTicks(2);
		float start = xp(horse);

		// 60 blocks, one per tick: two lots of travel experience.
		for (int i = 0; i < 60; i++) {
			singleplayer.getServer().runOnServer(server -> {
				Mob mount = PetRoster.findLoaded(server, horse);
				mount.snapTo(mount.getX() + 1.0, mount.getY(), mount.getZ(), mount.getYRot(), 0.0F);
			});
			context.waitTicks(1);
		}
		float travelled = xp(horse) - start;
		check(server -> Math.abs(travelled - 2.0F * PetLevels.MOUNT_TRAVEL_XP) < 0.01F,
				"60 blocks in the saddle should give 2 travel xp, got " + travelled);

		// A teleport is not travel.
		float beforeJump = xp(horse);
		singleplayer.getServer().runOnServer(server -> {
			Mob mount = PetRoster.findLoaded(server, horse);
			mount.snapTo(mount.getX() + 80.0, mount.getY(), mount.getZ(), mount.getYRot(), 0.0F);
		});
		context.waitTicks(3);
		check(server -> xp(server, horse) == beforeJump, "a teleport should give no travel xp");

		// Without the owner in the saddle, moving gives nothing.
		singleplayer.getServer().runOnServer(server -> player(server).stopRiding());
		context.waitTicks(1);
		float beforeEmpty = xp(horse);
		for (int i = 0; i < 30; i++) {
			singleplayer.getServer().runOnServer(server -> {
				Mob mount = PetRoster.findLoaded(server, horse);
				mount.snapTo(mount.getX() + 1.0, mount.getY(), mount.getZ(), mount.getYRot(), 0.0F);
			});
			context.waitTicks(1);
		}
		check(server -> xp(server, horse) == beforeEmpty, "a mount moving without its rider should get no travel xp");

		// Battle from the saddle: the rider's kill shares its experience with the mount.
		check(server -> {
			ServerPlayer player = player(server);
			Mob mount = PetRoster.findLoaded(server, horse);
			return player.startRiding(mount, true, false);
		}, "the owner should get back in the saddle");
		context.waitTicks(2);
		float beforeKill = xp(horse);
		singleplayer.getServer().runOnServer(server -> {
			ServerPlayer player = player(server);
			Mob zombie = spawn(player, EntityTypes.ZOMBIE, 3.0);
			zombie.hurtServer(player.level(), player.level().damageSources().playerAttack(player), 1000.0F);
		});
		context.waitTicks(1);
		check(server -> xp(server, horse) > beforeKill + 1.0F, "the mount should share its rider's kill");
	}

	private float xp(UUID pet) {
		return singleplayer.getServer().computeOnServer(server -> xp(server, pet));
	}

	/** Total experience, counting the levels gained (each level's need added back). */
	private static float xp(MinecraftServer server, UUID pet) {
		Mob mob = PetRoster.findLoaded(server, pet);
		var data = Pets.get(mob);
		return data.level() * 10000.0F + data.xp();
	}

	private static Mob spawn(ServerPlayer player, EntityType<? extends Mob> type, double dz) {
		Mob mob = type.create(player.level(), EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX(), player.getY(), player.getZ() + dz, 180.0F, 0.0F);
		player.level().addFreshEntity(mob);
		return mob;
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private interface ServerCheck {
		boolean test(MinecraftServer server);
	}

	private void check(ServerCheck check, String message) {
		if (!singleplayer.getServer().computeOnServer(check::test)) {
			throw new AssertionError(message);
		}
	}
}
