package com.cmsj.gametest;

import com.cmsj.Cmsj_pets;
import com.cmsj.client.ClientRoster;
import com.cmsj.item.CollarTier;
import com.cmsj.item.ModItems;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetConfig;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.level.PetProfiles;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;

/** Collar tiers, the config file, /pets reload and the pvp rule. */
public class PetCollarConfigGameTest implements FabricClientGameTest {
	private TestSingleplayerContext sp;
	private ClientGameTestContext context;

	@Override
	public void runTest(ClientGameTestContext context) {
		this.context = context;
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			this.sp = singleplayer;
			run("time set day");
			run("gamerule spawn_mobs false");
			run("difficulty easy");
			run("gamemode survival @a");
			context.waitTicks(20);
			try {
				collars();
				configFile();
				settings();
				pvp();
			} finally {
				server(server -> {
					PetConfig.set(PetConfig.Values.DEFAULT);
					return null;
				});
			}
		}
	}

	// ---------------------------------------------------------------- collars

	private void collars() {
		check(server -> List.of("collar", "iron_collar", "diamond_collar", "netherite_collar").stream().allMatch(name ->
				server.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Cmsj_pets.id(name))).isPresent()), "every collar has a recipe");
		check(server -> PetProfiles.get(EntityTypes.COW).collar() == CollarTier.LEATHER && PetProfiles.get(EntityTypes.HORSE).collar() == CollarTier.LEATHER
				&& PetProfiles.get(EntityTypes.ZOMBIE).collar() == CollarTier.IRON && PetProfiles.get(EntityTypes.WOLF).collar() == CollarTier.IRON
				&& PetProfiles.get(EntityTypes.ENDERMAN).collar() == CollarTier.DIAMOND && PetProfiles.get(EntityTypes.ALLAY).collar() == CollarTier.DIAMOND,
				"profiles say which collar each mob needs");

		UUID zombie = server(server -> weakened(server, EntityTypes.ZOMBIE, 3.0).getUUID());
		UUID enderman = server(server -> weakened(server, EntityTypes.ENDERMAN, -3.0).getUUID());
		check(server -> {
			useCollar(server, ModItems.COLLAR, mob(server, zombie));
			useCollar(server, ModItems.COLLAR, mob(server, enderman));
			useCollar(server, ModItems.IRON_COLLAR, mob(server, enderman));
			return !Pets.isPet(mob(server, zombie)) && !Pets.isPet(mob(server, enderman));
		}, "weak collars should be refused");
		check(server -> {
			useCollar(server, ModItems.IRON_COLLAR, mob(server, zombie));
			useCollar(server, ModItems.DIAMOND_COLLAR, mob(server, enderman));
			return Pets.isPet(mob(server, zombie)) && Pets.isPet(mob(server, enderman));
		}, "the right collar captures");
		cleanup(zombie, enderman);

		UUID skeleton = server(server -> weakened(server, EntityTypes.SKELETON, 3.0).getUUID());
		check(server -> {
			useCollar(server, ModItems.NETHERITE_COLLAR, mob(server, skeleton));
			return Pets.isPet(mob(server, skeleton));
		}, "a stronger collar captures weaker mobs too");
		cleanup(skeleton);
	}

	// ---------------------------------------------------------------- config file

	private void configFile() {
		check(server -> {
			try {
				Files.deleteIfExists(PetConfig.path());
				PetConfig.load();
				var json = JsonParser.parseString(Files.readString(PetConfig.path())).getAsJsonObject();
				return json.has("limits") && json.has("pvp") && json.has("disabled_mobs") && json.has("min_health") && json.has("level_growth") && json.size() == 14
						&& PetConfig.Values.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().equals(PetConfig.Values.DEFAULT);
			} catch (IOException e) {
				throw new AssertionError(e);
			}
		}, "the config file is written with every default spelled out");
		check(server -> {
			try {
				String before = Files.readString(PetConfig.path());
				Files.writeString(PetConfig.path(), "{\"limits\": {\"combat\": {\"in_world\": 2, \"owned\": 5}}, \"pvp\": true}");
				boolean loaded = PetConfig.load() == null && PetCategory.COMBAT.maxActive() == 2 && PetCategory.COMBAT.maxTotal() == 5
						&& PetCategory.SUSTENANCE.maxActive() == 10 && PetConfig.get().pvp();
				Files.writeString(PetConfig.path(), "{\"limits\": {\"combat\": {\"in_world\": \"many\"");
				boolean kept = PetConfig.load() != null && PetCategory.COMBAT.maxActive() == 2;
				Files.writeString(PetConfig.path(), before);
				return loaded && kept;
			} catch (IOException e) {
				throw new AssertionError(e);
			}
		}, "the file is read, and a broken file keeps the settings in use");

		// The roster packet carries the server's limits to the pets screen.
		server(server -> {
			PetConfig.applyToWorld(server);
			return null;
		});
		context.waitTicks(5);
		if (context.computeOnClient(client -> ClientRoster.maxActive(PetCategory.COMBAT)) != 2) {
			throw new AssertionError("the client should get the server's limits");
		}
		run("pets reload");
		context.waitTicks(5);
		check(server -> PetCategory.COMBAT.maxActive() == 6 && !PetConfig.get().pvp(), "/pets reload reads the file again");
		if (context.computeOnClient(client -> ClientRoster.maxActive(PetCategory.COMBAT)) != 6) {
			throw new AssertionError("/pets reload sends the new limits");
		}
	}

	// ---------------------------------------------------------------- settings

	private void settings() {
		UUID pet = server(server -> {
			Mob zombie = pet(server, EntityTypes.ZOMBIE, 2.0);
			return zombie.getUUID();
		});
		check(server -> mob(server, pet).getMaxHealth() == 10.0F, "a level-1 zombie pet has half the vanilla health");
		check(server -> {
			PetConfig.set(values("{\"level_one_strength\": 1.0, \"revive_seconds\": 3, \"knockout_minutes\": 1, \"cooldown_multiplier\": 0.5,"
					+ " \"production_multiplier\": 2.0, \"max_level\": 10, \"hostile_capture_health\": 0.9, \"disabled_mobs\": [\"minecraft:spider\"]}"));
			PetLevels.refresh(mob(server, pet));
			return mob(server, pet).getMaxHealth() == 20.0F && PetDowned.reviveTicks() == 60 && PetDowned.recoveryTicks() == 1200
					&& PetConfig.cooldown(100) == 50 && PetProfiles.get(EntityTypes.ZOMBIE).maxLevel() == 10;
		}, "settings change strength, revive time, knockout rest, cooldowns and level cap");
		UUID healthy = server(server -> {
			Mob zombie = weakened(server, EntityTypes.ZOMBIE, -3.0);
			zombie.setHealth(zombie.getMaxHealth() * 0.8F);
			useCollar(server, ModItems.IRON_COLLAR, zombie);
			return zombie.getUUID();
		});
		UUID spider = server(server -> {
			Mob mob = weakened(server, EntityTypes.SPIDER, 4.0);
			useCollar(server, ModItems.NETHERITE_COLLAR, mob);
			return mob.getUUID();
		});
		check(server -> Pets.isPet(mob(server, healthy)), "hostile_capture_health lets a healthier zombie be captured");
		check(server -> !Pets.isPet(mob(server, spider)), "a disabled mob can't be captured");
		server(server -> {
			PetConfig.set(PetConfig.Values.DEFAULT);
			return null;
		});
		cleanup(pet, healthy, spider);
	}

	// ---------------------------------------------------------------- pvp

	private void pvp() {
		UUID[] ids = server(server -> {
			Mob mine = pet(server, EntityTypes.WOLF, 2.0);
			Mob theirs = weakened(server, EntityTypes.WOLF, -2.0);
			// A pet of another player, who isn't online.
			theirs.setAttached(PetAttachments.PET, PetData.of(UUID.randomUUID()));
			return new UUID[]{mine.getUUID(), theirs.getUUID()};
		});
		check(server -> {
			Mob mine = mob(server, ids[0]);
			Mob theirs = mob(server, ids[1]);
			var source = level(server).damageSources().mobAttack(mine);
			return PetConfig.pvpBlocked(mine, theirs) && !mine.canAttack(theirs)
					&& !ServerLivingEntityEvents.ALLOW_DAMAGE.invoker().allowDamage(theirs, source, 2.0F)
					&& !PetConfig.pvpBlocked(mine, player(server));
		}, "with pvp off, pets leave other players' pets alone (and never their owner's side)");
		check(server -> {
			PetConfig.set(values("{\"pvp\": true}"));
			Mob mine = mob(server, ids[0]);
			Mob theirs = mob(server, ids[1]);
			boolean allowed = !PetConfig.pvpBlocked(mine, theirs) && mine.canAttack(theirs);
			PetConfig.set(PetConfig.Values.DEFAULT);
			return allowed;
		}, "with pvp on, pets fight other players' pets");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- helpers

	private static PetConfig.Values values(String json) {
		return PetConfig.Values.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
	}

	private void run(String command) {
		sp.getServer().runCommand(command);
	}

	private interface ServerCall<T> {
		T call(MinecraftServer server);
	}

	private interface ServerCheck {
		boolean test(MinecraftServer server);
	}

	private <T> T server(ServerCall<T> call) {
		return sp.getServer().computeOnServer(call::call);
	}

	private void check(ServerCheck check, String message) {
		if (!sp.getServer().computeOnServer(check::test)) {
			throw new AssertionError(message);
		}
	}

	private void cleanup(UUID... ids) {
		server(server -> {
			for (UUID id : ids) {
				Entity entity = server.overworld().getEntity(id);
				if (entity != null) {
					entity.discard();
				}
			}
			return null;
		});
		context.waitTicks(5);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static ServerLevel level(MinecraftServer server) {
		return server.overworld();
	}

	private static Mob mob(MinecraftServer server, UUID id) {
		Entity entity = server.overworld().getEntity(id);
		if (!(entity instanceof Mob mob)) {
			throw new AssertionError("Mob " + id + " is not loaded");
		}
		return mob;
	}

	private static void useCollar(MinecraftServer server, Item collar, Mob mob) {
		ServerPlayer player = player(server);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(collar, 4));
		UseEntityCallback.EVENT.invoker().interact(player, level(server), InteractionHand.MAIN_HAND, mob, null);
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
	}

	/** A wild mob that stands still, at 40% health so hostile ones accept a collar. */
	private static Mob weakened(MinecraftServer server, EntityType<? extends Mob> type, double dx) {
		ServerPlayer player = player(server);
		Mob mob = type.create(player.level(), EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX() + dx, player.getY(), player.getZ() + 4.0, 180.0F, 0.0F);
		mob.setNoAi(true);
		player.level().addFreshEntity(mob);
		mob.setHealth(mob.getMaxHealth() * 0.4F);
		return mob;
	}

	private static Mob pet(MinecraftServer server, EntityType<? extends Mob> type, double dx) {
		ServerPlayer player = player(server);
		Mob mob = type.create(player.level(), EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX() + dx, player.getY(), player.getZ() + 4.0, 180.0F, 0.0F);
		player.level().addFreshEntity(mob);
		Pets.makePet(mob, player);
		Pets.setOrder(mob, PetOrder.STAY);
		return mob;
	}
}
