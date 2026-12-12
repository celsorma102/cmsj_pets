package com.cmsj.gametest;

import com.cmsj.client.screen.PetStatsScreen;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStatsReport;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Levels make pets stronger than the vanilla mob, faster for stronger mobs (collar tier); the attributes tab lists it all. */
public class PetScaleGameTest implements FabricClientGameTest {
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
			scaling();
			report();
		}
	}

	private void scaling() {
		// Level 1 stays at half; level 30 depends on the collar: leather 1.08, iron 1.37, diamond 1.805, netherite 2.24 of the vanilla mob.
		Map<EntityType<? extends Mob>, Double> expected = Map.of(EntityTypes.COW, 1.08, EntityTypes.ZOMBIE, 1.37,
				EntityTypes.ENDERMAN, 1.805, EntityTypes.WITHER_SKELETON, 2.24);
		for (var entry : expected.entrySet()) {
			check(server -> {
				Mob pet = spawn(server, entry.getKey(), 0.0, 5.0, true);
				double vanilla = vanillaHealth(server, entry.getKey());
				double atOne = pet.getMaxHealth();
				PetLevels.setLevel(pet, 30);
				double atThirty = pet.getMaxHealth();
				return Math.abs(PetSkills.share(pet) - entry.getValue()) < 0.001 && Math.abs(atThirty - vanilla * entry.getValue()) < 0.1
						&& atThirty > atOne && (entry.getKey() == EntityTypes.COW || Math.abs(atOne - vanilla * 0.5) < 0.01);
			}, entry.getKey() + " should reach " + entry.getValue() + " of its vanilla health at level 30");
		}

		// Stronger mobs gain more per level, and every level-up is felt at once (no reload needed).
		UUID[] ids = server(server -> new UUID[]{spawn(server, EntityTypes.ZOMBIE, -2.0, 5.0, true).getUUID(),
				spawn(server, EntityTypes.WITHER_SKELETON, 2.0, 5.0, true).getUUID()});
		double[] before = server(server -> new double[]{mob(server, ids[0]).getMaxHealth(), mob(server, ids[1]).getMaxHealth()});
		singleplayer.getServer().runOnServer(server -> {
			PetLevels.addXp(mob(server, ids[0]), 1000.0F);
			PetLevels.addXp(mob(server, ids[1]), 1000.0F);
		});
		check(server -> {
			double zombie = mob(server, ids[0]).getMaxHealth() / before[0];
			double skeleton = mob(server, ids[1]).getMaxHealth() / before[1];
			return Pets.get(mob(server, ids[0])).level() > 1 && zombie > 1.0 && skeleton > zombie;
		}, "levelling up should raise max health, more for the stronger mob");
	}

	private void report() {
		UUID id = server(server -> {
			Mob pet = spawn(server, EntityTypes.CAVE_SPIDER, 0.0, 3.0, true);
			Pets.setOrder(pet, PetOrder.STAY);
			PetLevels.setLevel(pet, 12);
			return pet.getUUID();
		});
		check(server -> {
			List<PetStatsReport.Entry> entries = PetStatsReport.build(mob(server, id));
			return has(entries, PetStatsReport.Section.GENERAL, "Level") && has(entries, PetStatsReport.Section.GENERAL, "Health")
					&& has(entries, PetStatsReport.Section.OFFENSE, "Attack damage") && has(entries, PetStatsReport.Section.DEFENSE, "Armor") == mob(server, id).getAttributeValue(Attributes.ARMOR) > 0.0
					&& has(entries, PetStatsReport.Section.MOVEMENT, "Speed") && has(entries, PetStatsReport.Section.EFFECTS, "On hit");
		}, "the report should list the pet's overview, offense, movement and its contact effect");

		context.waitTicks(5);
		int entity = server(server -> mob(server, id).getId());
		context.runOnClient(minecraft -> PetStatsScreen.open(minecraft, (Mob) minecraft.level.getEntity(entity)));
		context.waitForScreen(PetStatsScreen.class);
		context.waitTicks(10);
		context.takeScreenshot("pet_stats");
	}

	private static boolean has(List<PetStatsReport.Entry> entries, PetStatsReport.Section section, String label) {
		return entries.stream().anyMatch(e -> e.section() == section && e.label().getString().equals(label));
	}

	private static double vanillaHealth(MinecraftServer server, EntityType<? extends Mob> type) {
		return type.create(server.overworld(), EntitySpawnReason.COMMAND).getMaxHealth();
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
