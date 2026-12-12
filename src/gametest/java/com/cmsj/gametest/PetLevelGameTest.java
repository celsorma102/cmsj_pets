package com.cmsj.gametest;

import com.cmsj.client.screen.PetScreen;
import com.cmsj.client.screen.PetSkillsScreen;
import com.cmsj.client.screen.PetsScreen;
import com.cmsj.menu.PetMenus;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.roster.PetActionPayload;
import com.cmsj.pet.roster.PetKeeper;
import com.cmsj.pet.roster.PetRoster;
import com.cmsj.pet.skill.PetSkills;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.UUID;
import java.util.function.Function;

/**
 * Experience: kill, assist when the player lands the last hit, assist when another pet does, level up bonuses,
 * and levels kept through store and summon.
 */
public class PetLevelGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getServer().runCommand("time set day");
			singleplayer.getServer().runCommand("gamerule spawn_mobs false");
			context.waitTicks(20);

			UUID archer = spawn(singleplayer, EntityTypes.SKELETON, -1.5, true);
			UUID boomer = spawn(singleplayer, EntityTypes.CREEPER, 1.5, true);

			// Pets start at half their vanilla health and damage: skeleton 20 -> 10 hp, 2 -> 1 attack.
			check(singleplayer, server -> Math.abs(pet(server, archer).getMaxHealth() - 10.0F) < 0.01F
					&& Math.abs(pet(server, archer).getAttributeValue(Attributes.ATTACK_DAMAGE) - 1.0) < 0.01,
					"a level 1 skeleton pet should have half the vanilla health and damage");

			// 1. The skeleton kills a 20 hp mob alone: damage XP (20 x 0.5) + kill XP (20) = 30 -> level 2 (needs 20), 10 left.
			singleplayer.getServer().runOnServer(server -> {
				Mob victim = victim(server);
				hit(victim, pet(server, archer), level -> level.damageSources().mobAttack(pet(server, archer)), 100.0F);
			});
			expect(singleplayer, archer, 2, 10.0F, "kill");

			// 2. Assist, player's last hit: 5 damage (2.5) + half the kill (10) -> 22.5.
			UUID second = singleplayer.getServer().computeOnServer(server -> {
				Mob victim = victim(server);
				hit(victim, pet(server, archer), level -> level.damageSources().mobAttack(pet(server, archer)), 5.0F);
				return victim.getUUID();
			});
			context.waitTicks(25); // hurt cooldown
			singleplayer.getServer().runOnServer(server -> hit(mob(server, second), player(server),
					level -> level.damageSources().playerAttack(player(server)), 100.0F));
			expect(singleplayer, archer, 2, 22.5F, "assist with the player's last hit");
			// Level 2 of an iron-collar mob: 3% of the vanilla 20 health on top of the half.
			check(singleplayer, server -> Math.abs(pet(server, archer).getMaxHealth() - 10.6F) < 0.01F,
					"each level should add its share of the vanilla health");

			// 3. Assist, another pet's last hit: 4 damage (2) + half the kill (10) -> 34.5.
			//    The creeper's killing blow takes the 16 health left (8) + the kill (20) = 28 -> level 2, 8 left.
			UUID third = singleplayer.getServer().computeOnServer(server -> {
				Mob victim = victim(server);
				hit(victim, pet(server, archer), level -> level.damageSources().mobAttack(pet(server, archer)), 4.0F);
				return victim.getUUID();
			});
			context.waitTicks(25);
			singleplayer.getServer().runOnServer(server -> hit(mob(server, third), pet(server, boomer),
					level -> level.damageSources().mobAttack(pet(server, boomer)), 100.0F));
			expect(singleplayer, archer, 2, 34.5F, "assist with another pet's last hit");
			expect(singleplayer, boomer, 2, 8.0F, "the creeper's kill");

			// 4. Skills: 1 point per level plus 1 per milestone (10, 20, 30); tiers locked until enough points are spent in the branch.
			if (PetSkills.pointsTotal(9) != 9 || PetSkills.pointsTotal(10) != 11 || PetSkills.pointsTotal(29) != 31
					|| PetSkills.pointsTotal(30) != 33) {
				throw new AssertionError("milestones at 10, 20 and 30 should give a bonus point");
			}
			singleplayer.getServer().runOnServer(server -> PetLevels.setLevel(pet(server, archer), 12));
			learn(singleplayer, archer, "vigor", PetSkills.LearnResult.LEARNED);
			learn(singleplayer, archer, "vigor", PetSkills.LearnResult.LEARNED);
			// Level 12 of an iron-collar mob has 83% of the vanilla 20 health (16.6); two ranks of vigor add 4.
			check(singleplayer, server -> Math.abs(pet(server, archer).getMaxHealth() - 20.6F) < 0.01F,
					"two ranks of vigor should give +4 max health (16.6 -> 20.6)");
			learn(singleplayer, archer, "dodge", PetSkills.LearnResult.LOCKED);
			learn(singleplayer, archer, "made_up", PetSkills.LearnResult.UNKNOWN);
			for (int i = 0; i < 4; i++) {
				learn(singleplayer, archer, "armor", PetSkills.LearnResult.LEARNED);
			}
			learn(singleplayer, archer, "armor", PetSkills.LearnResult.MAXED);
			learn(singleplayer, archer, "dodge", PetSkills.LearnResult.LEARNED);
			check(singleplayer, server -> Math.abs(pet(server, archer).getAttributeValue(Attributes.ARMOR) - 4.0) < 0.01
					&& PetSkills.available(Pets.get(pet(server, archer))) == 6, "armor 4 and 6 points left (12 levels + the level 10 milestone)");
			singleplayer.getServer().runOnServer(server -> PetSkills.reset(pet(server, archer)));
			check(singleplayer, server -> Math.abs(pet(server, archer).getMaxHealth() - 16.6F) < 0.01F
					&& PetSkills.available(Pets.get(pet(server, archer))) == 13, "reset gives every point back");
			for (String node : new String[]{"sharp_arrows", "sharp_arrows", "sharp_arrows", "quick_draw", "headshot", "agility", "vigor", "vigor"}) {
				learn(singleplayer, archer, node, node.equals("headshot") ? PetSkills.LearnResult.LOCKED : PetSkills.LearnResult.LEARNED);
			}
			learn(singleplayer, boomer, "charged", PetSkills.LearnResult.LOCKED);

			// 5. Store and summon keep the level, the experience and the skills.
			singleplayer.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				PetKeeper.store(player, archer);
				PetKeeper.summon(player, archer);
			});
			context.waitTicks(5);
			expect(singleplayer, archer, 12, 0.0F, "store and summon");
			check(singleplayer, server -> Math.abs(pet(server, archer).getMaxHealth() - 20.6F) < 0.01F
					&& Pets.get(pet(server, archer)).rank("sharp_arrows") == 3,
					"skills should survive store and summon");

			singleplayer.getServer().runOnServer(server -> {
				Mob pet = pet(server, archer);
				Pets.setOrder(pet, PetOrder.STAY);
				pet.snapTo(player(server).getX() - 1.5, player(server).getY(), player(server).getZ() + 3.0, 180.0F, 0.0F);
				PetMenus.open(player(server), pet);
			});
			context.waitForScreen(PetScreen.class);
			context.waitTicks(10);
			context.takeScreenshot("pet_level_screen");

			// 6. The skill tree screen: click a node to learn it, hover it for the tooltip.
			int archerId = singleplayer.getServer().computeOnServer(server -> pet(server, archer).getId());
			context.setScreen(() -> null);
			context.waitTicks(2);
			context.runOnClient(minecraft -> minecraft.gui.setScreen(new PetSkillsScreen((Mob) minecraft.level.getEntity(archerId))));
			context.waitForScreen(PetSkillsScreen.class);
			double[] vigor = context.computeOnClient(minecraft -> {
				double scale = minecraft.getWindow().getGuiScale();
				int left = (minecraft.getWindow().getGuiScaledWidth() - 320) / 2;
				int top = (minecraft.getWindow().getGuiScaledHeight() - 236) / 2;
				// Resistance card, first tier, first of two nodes.
				return new double[]{(left + 214 + 24 + 11) * scale, (top + 45 + 11) * scale};
			});
			context.getInput().setCursorPos(vigor[0], vigor[1]);
			context.getInput().pressMouse(0);
			context.waitTicks(5);
			check(singleplayer, server -> Pets.get(pet(server, archer)).rank("vigor") == 3, "clicking vigor should learn a rank");
			context.waitTicks(5);
			context.takeScreenshot("pet_skills_skeleton");

			context.setScreen(() -> null);
			context.runOnClient(minecraft -> ClientPlayNetworking.send(PetActionPayload.of(PetActionPayload.Action.OPEN)));
			context.waitForScreen(PetsScreen.class);
			context.waitTicks(10);
			context.takeScreenshot("pet_level_list");
		}
	}

	private static void learn(TestSingleplayerContext singleplayer, UUID id, String node, PetSkills.LearnResult expected) {
		PetSkills.LearnResult result = singleplayer.getServer().computeOnServer(server -> PetSkills.learn(pet(server, id), node));
		if (result != expected) {
			throw new AssertionError("learn " + node + ": expected " + expected + " but got " + result);
		}
	}

	private static void hit(Mob victim, Entity attacker, Function<ServerLevel, DamageSource> source, float amount) {
		ServerLevel level = (ServerLevel) victim.level();
		victim.hurtServer(level, source.apply(level), amount);
	}

	/** A wild skeleton without AI or armor, immune to sunlight: 20 max health. */
	private static Mob victim(MinecraftServer server) {
		ServerPlayer player = player(server);
		Mob mob = EntityTypes.SKELETON.create(player.level(), EntitySpawnReason.COMMAND);
		mob.setNoAi(true);
		// No sun damage: only the hits of the test may hurt it.
		mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, -1));
		mob.snapTo(player.getX(), player.getY(), player.getZ() + 6.0, 0.0F, 0.0F);
		player.level().addFreshEntity(mob);
		return mob;
	}

	private interface ServerCheck {
		boolean test(MinecraftServer server);
	}

	private static void check(TestSingleplayerContext singleplayer, ServerCheck check, String message) {
		if (!singleplayer.getServer().computeOnServer(check::test)) {
			throw new AssertionError(message);
		}
	}

	private static void expect(TestSingleplayerContext singleplayer, UUID id, int level, float xp, String step) {
		String found = singleplayer.getServer().computeOnServer(server -> {
			PetData data = Pets.get(pet(server, id));
			return data.level() + " / " + data.xp();
		});
		boolean ok = singleplayer.getServer().computeOnServer(server -> {
			PetData data = Pets.get(pet(server, id));
			return data.level() == level && Math.abs(data.xp() - xp) < 0.01F;
		});
		if (!ok) {
			throw new AssertionError(step + ": expected level " + level + " / xp " + xp + " but got " + found);
		}
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static Mob mob(MinecraftServer server, UUID id) {
		return (Mob) player(server).level().getEntity(id);
	}

	private static Mob pet(MinecraftServer server, UUID id) {
		Mob pet = PetRoster.findLoaded(server, id);
		if (pet == null) {
			throw new AssertionError("Pet " + id + " is not loaded");
		}
		return pet;
	}

	private static UUID spawn(TestSingleplayerContext singleplayer, EntityType<? extends Mob> type, double xOffset, boolean stay) {
		return singleplayer.getServer().computeOnServer(server -> {
			ServerPlayer player = player(server);
			Mob mob = type.create(player.level(), EntitySpawnReason.COMMAND);
			mob.snapTo(player.getX() + xOffset, player.getY(), player.getZ() + 3.0, 180.0F, 0.0F);
			player.level().addFreshEntity(mob);
			Pets.makePet(mob, player);
			if (stay) {
				Pets.setOrder(mob, PetOrder.STAY);
			}
			return mob.getUUID();
		});
	}
}
