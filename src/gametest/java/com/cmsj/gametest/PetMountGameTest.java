package com.cmsj.gametest;

import com.cmsj.client.screen.PetsScreen;
import com.cmsj.item.ModItems;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKindRegistry;
import com.cmsj.pet.kind.PetMounts;
import com.cmsj.pet.kind.mount.DonkeyKind;
import com.cmsj.pet.roster.PetActionPayload;
import com.cmsj.pet.roster.PetKeeper;
import com.cmsj.pet.roster.PetRoster;
import com.cmsj.pet.skill.PetAbilities;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Mounts: their own category (1 in the world, 10 owned) and tab, capture after the vanilla taming, summoning swaps
 * the mount out, saddlebags and the other common skills, and the unique abilities of each mount.
 */
public class PetMountGameTest implements FabricClientGameTest {
	private TestSingleplayerContext sp;
	private ClientGameTestContext context;

	@Override
	public void runTest(ClientGameTestContext context) {
		this.context = context;
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			this.sp = singleplayer;
			run("time set day");
			run("gamerule spawn_mobs false");
			run("gamerule spawn_phantoms false");
			run("difficulty easy");
			run("gamemode survival @a");
			context.waitTicks(20);
			context.getInput().lookAt(0.0F, 25.0F);

			captureAndSwap();
			donkey();
			llama();
			camel();
			happyGhast();
			context.runOnClient(minecraft -> {
				if (minecraft.gui.screen() instanceof PetsScreen screen) {
					screen.showTab(PetCategory.COMBAT);
				}
			});
		}
	}

	// ---------------------------------------------------------------- capture, limits, swap, tab

	private void captureAndSwap() {
		check(server -> PetCategory.MOUNT.maxActive() == 1 && PetCategory.MOUNT.maxTotal() == 10, "mount limits 1/10");
		Map<EntityType<?>, SkillTree> trees = Map.of(EntityTypes.HORSE, SkillTrees.HORSE, EntityTypes.DONKEY, SkillTrees.DONKEY,
				EntityTypes.MULE, SkillTrees.DONKEY, EntityTypes.LLAMA, SkillTrees.LLAMA, EntityTypes.CAMEL, SkillTrees.CAMEL,
				EntityTypes.HAPPY_GHAST, SkillTrees.HAPPY_GHAST);
		for (var entry : trees.entrySet()) {
			check(server -> PetCategory.of(entry.getKey()) == PetCategory.MOUNT && PetKindRegistry.tree(entry.getKey()) == entry.getValue()
					&& entry.getValue().category() == PetCategory.MOUNT, entry.getKey() + " should be a mount with its tree");
		}
		for (SkillTree tree : List.of(SkillTrees.HORSE, SkillTrees.DONKEY, SkillTrees.LLAMA, SkillTrees.CAMEL, SkillTrees.HAPPY_GHAST)) {
			check(server -> tree.nodes().stream().filter(node -> node.tier() == 3).count() == 3 && tree.totalRanks() > 33,
					tree.id() + " should have 3 uniques and more ranks than points");
		}

		UUID horse = server(server -> {
			Mob wild = wild(server, EntityTypes.HORSE, 2.0, 4.0, false);
			useCollar(server, wild);
			return wild.getUUID();
		});
		check(server -> !Pets.isPet(mob(server, horse)), "an untamed horse should refuse the collar");
		server(server -> {
			((AbstractHorse) mob(server, horse)).tameWithName(player(server));
			useCollar(server, mob(server, horse));
			return null;
		});
		check(server -> {
			Mob pet = mob(server, horse);
			return Pets.isPet(pet) && PetCategory.isMount(pet) && !Pets.mayFight(pet) && PetSkills.tree(pet) == SkillTrees.HORSE
					&& PetRoster.activeCount(player(server), PetCategory.MOUNT) == 1;
		}, "a tamed horse should become the mount out");

		UUID camel = server(server -> {
			Mob wild = wild(server, EntityTypes.CAMEL, -3.0, 4.0, false);
			useCollar(server, wild);
			return wild.getUUID();
		});
		check(server -> PetRoster.find(player(server), camel).map(record -> record.stored()).orElse(false)
				&& PetRoster.activeCount(player(server), PetCategory.MOUNT) == 1 && PetRoster.totalCount(player(server), PetCategory.MOUNT) == 2,
				"with a mount out, a captured camel should be stored");
		server(server -> {
			PetKeeper.summon(player(server), camel);
			return null;
		});
		check(server -> PetRoster.find(player(server), horse).map(record -> record.stored()).orElse(false)
				&& PetRoster.find(player(server), camel).map(record -> !record.stored()).orElse(false)
				&& PetRoster.activeCount(player(server), PetCategory.MOUNT) == 1, "summoning the camel should store the horse");
		server(server -> {
			Mob llama = wild(server, EntityTypes.LLAMA, 4.0, 6.0, false);
			((AbstractHorse) llama).tameWithName(player(server));
			useCollar(server, llama);
			useCollar(server, wild(server, EntityTypes.HAPPY_GHAST, -6.0, 8.0, false));
			Mob donkey = wild(server, EntityTypes.DONKEY, 0.0, 6.0, false);
			((AbstractHorse) donkey).tameWithName(player(server));
			useCollar(server, donkey);
			return null;
		});
		check(server -> PetRoster.totalCount(player(server), PetCategory.MOUNT) == 5 && PetRoster.activeCount(player(server), PetCategory.MOUNT) == 1,
				"5 mounts, 1 out");

		context.waitTicks(20);
		context.runOnClient(minecraft -> ClientPlayNetworking.send(PetActionPayload.of(PetActionPayload.Action.OPEN)));
		context.waitForScreen(PetsScreen.class);
		context.runOnClient(minecraft -> ((PetsScreen) minecraft.gui.screen()).showTab(PetCategory.MOUNT));
		context.waitTicks(10);
		context.takeScreenshot("pets_tab_mount");
		context.runOnClient(minecraft -> ((PetsScreen) minecraft.gui.screen()).showTab(PetCategory.COMBAT));
		context.setScreen(() -> null);

		server(server -> {
			for (var record : List.copyOf(PetRoster.get(player(server)))) {
				Entity entity = server.overworld().getEntity(record.id());
				if (entity instanceof Mob mob) {
					mob.kill(level(server));
				}
				PetRoster.remove(player(server), record.id());
			}
			return null;
		});
		context.waitTicks(5);
	}

	// ---------------------------------------------------------------- donkey: the common skills and its uniques

	private void donkey() {
		UUID[] ids = server(server -> {
			Mob donkey = pet(server, EntityTypes.DONKEY, 0.0, 2.0);
			grant(donkey, "saddlebags", 3, "deep_bags", 1, "collector", 3, "night_eyes", 1, "steady_ride", 3, "surefoot", 2,
					"caravan", 1, "stubborn_kick", 1, "spur", 2, "tireless", 2);
			Mob wolf = pet(server, EntityTypes.WOLF, 3.0, 3.0);
			return new UUID[]{donkey.getUUID(), wolf.getUUID(), wild(server, EntityTypes.VINDICATOR, -3.0, 4.0, false).getUUID()};
		});
		check(server -> {
			Mob donkey = mob(server, ids[0]);
			ItemStack left = PetMounts.stash(donkey, new ItemStack(Items.DIAMOND, 5));
			return PetMounts.bagRows(donkey) == 6 && left.isEmpty() && PetMounts.bags(donkey).stream().anyMatch(stack -> stack.is(Items.DIAMOND));
		}, "saddlebags with deep bags: 6 rows that keep items");
		check(server -> PetMounts.openBags(player(server), mob(server, ids[0])) && player(server).containerMenu instanceof ChestMenu menu
				&& menu.getRowCount() == 6, "the owner should open the saddlebags");
		context.waitForScreen(ContainerScreen.class);
		context.waitTicks(5);
		context.takeScreenshot("mount_saddlebags");
		server(server -> {
			player(server).closeContainer();
			return null;
		});
		context.setScreen(() -> null);

		check(server -> player(server).startRiding(mob(server, ids[0]), true, false), "the owner should mount the donkey");
		server(server -> {
			Mob donkey = mob(server, ids[0]);
			ItemEntity item = new ItemEntity(level(server), donkey.getX() + 3.0, donkey.getY(), donkey.getZ(), new ItemStack(Items.EMERALD, 3));
			item.setNoPickUpDelay();
			level(server).addFreshEntity(item);
			return null;
		});
		context.waitTicks(105);
		check(server -> PetMounts.bags(mob(server, ids[0])).stream().anyMatch(stack -> stack.is(Items.EMERALD)),
				"collector should pull items into the saddlebags");
		check(server -> player(server).hasEffect(MobEffects.NIGHT_VISION), "night eyes should give the rider Night Vision");
		check(server -> mob(server, ids[1]).hasEffect(MobEffects.SPEED), "caravan should speed up the owner's pets");
		check(server -> near(PetAbilities.modifyDamage(player(server), level(server), level(server).damageSources().generic(), 10.0F), 8.2F),
				"steady ride should protect the rider");
		check(server -> PetAbilities.modifyDamage(player(server), level(server), level(server).damageSources().fall(), 10.0F) == 0.0F
				&& PetAbilities.modifyDamage(mob(server, ids[0]), level(server), level(server).damageSources().fall(), 10.0F) == 0.0F,
				"surefoot should stop fall damage for the mount and its rider");
		context.takeScreenshot("mount_donkey_ride");
		server(server -> {
			player(server).stopRiding();
			return null;
		});
		check(server -> {
			Mob donkey = mob(server, ids[0]);
			LivingEntity vindicator = (LivingEntity) server.overworld().getEntity(ids[2]);
			float before = vindicator.getHealth();
			donkey.removeEffect(MobEffects.SPEED);
			donkey.hurtServer(level(server), level(server).damageSources().mobAttack(vindicator), 1.0F);
			MobEffectInstance speed = donkey.getEffect(MobEffects.SPEED);
			return near(vindicator.getHealth(), before - DonkeyKind.STUBBORN_KICK_DAMAGE) && speed != null && speed.getAmplifier() == 1;
		}, "stubborn kick should hit back and spur should give Speed II");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- llama

	private void llama() {
		UUID[] ids = server(server -> {
			Mob llama = pet(server, EntityTypes.LLAMA, 0.0, 2.0);
			grant(llama, "trek", 1, "spit_guard", 1, "thick_wool", 1);
			return new UUID[]{llama.getUUID(), wild(server, EntityTypes.ZOMBIE, 4.0, 5.0, false).getUUID()};
		});
		context.waitTicks(3);
		check(server -> mob(server, ids[0]).isSaddled(), "trek should give the llama a saddle");
		check(server -> player(server).startRiding(mob(server, ids[0]), true, false)
				&& mob(server, ids[0]).getControllingPassenger() == player(server), "the owner should steer the llama");
		check(server -> near(PetAbilities.modifyDamage(mob(server, ids[0]), level(server), level(server).damageSources().fall(), 10.0F), 5.0F)
				&& near(PetAbilities.modifyDamage(player(server), level(server), level(server).damageSources().fall(), 10.0F), 5.0F),
				"thick wool should halve fall damage for the llama and its rider");
		server(server -> {
			player(server).stopRiding();
			mob(server, ids[1]).setTarget(player(server));
			return null;
		});
		context.waitTicks(25);
		check(server -> !PetCooldowns.ready(mob(server, ids[0]), PetStat.SPIT_GUARD), "spit guard should spit at a monster going for the owner");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- camel

	private void camel() {
		UUID[] ids = server(server -> {
			Mob camel = pet(server, EntityTypes.CAMEL, 0.0, 3.0);
			grant(camel, "dune_runner", 1, "oasis", 1, "sandstorm", 1);
			level(server).setBlockAndUpdate(camel.blockPosition().below(), Blocks.SAND.defaultBlockState());
			return new UUID[]{camel.getUUID(), wild(server, EntityTypes.ZOMBIE, 3.0, 5.0, false).getUUID()};
		});
		context.waitTicks(5);
		check(server -> player(server).startRiding(mob(server, ids[0]), true, false), "the owner should mount the camel");
		context.waitTicks(45);
		check(server -> player(server).hasEffect(MobEffects.REGENERATION), "oasis should give the riders Regeneration");
		check(server -> {
			MobEffectInstance speed = mob(server, ids[0]).getEffect(MobEffects.SPEED);
			return speed != null && speed.getAmplifier() == 1;
		}, "dune runner should give Speed II on sand");
		check(server -> {
			Mob camel = mob(server, ids[0]);
			Mob zombie = mob(server, ids[1]);
			camel.hurtServer(level(server), level(server).damageSources().mobAttack(zombie), 1.0F);
			return zombie.hasEffect(MobEffects.BLINDNESS) && zombie.hasEffect(MobEffects.SLOWNESS);
		}, "sandstorm should blind and slow the attacker");
		server(server -> {
			player(server).stopRiding();
			return null;
		});
		cleanup(ids);
	}

	// ---------------------------------------------------------------- happy ghast

	private void happyGhast() {
		UUID[] ids = server(server -> {
			Mob ghast = pet(server, EntityTypes.HAPPY_GHAST, 0.0, 6.0);
			grant(ghast, "tailwind", 1, "cloud_dock", 1, "ghast_guard", 1, "wingbeat", 5);
			return new UUID[]{ghast.getUUID(), wild(server, EntityTypes.ZOMBIE, 6.0, 6.0, false).getUUID()};
		});
		double base = server(server -> mob(server, ids[0]).getAttributeValue(Attributes.FLYING_SPEED));
		check(server -> player(server).startRiding(mob(server, ids[0]), true, false), "the owner should board the ghast");
		context.waitTicks(3);
		check(server -> mob(server, ids[0]).getAttributeValue(Attributes.FLYING_SPEED) > base * 1.3, "tailwind should speed up the ridden ghast");
		context.takeScreenshot("mount_ghast_ride");
		server(server -> {
			player(server).stopRiding();
			return null;
		});
		context.waitTicks(2);
		check(server -> player(server).hasEffect(MobEffects.SLOW_FALLING), "cloud dock should give Slow Falling to who gets off");
		check(server -> mob(server, ids[0]).getAttributeValue(Attributes.FLYING_SPEED) < base * 1.01, "tailwind ends without a rider");
		check(server -> {
			Mob ghast = mob(server, ids[0]);
			Mob zombie = mob(server, ids[1]);
			ghast.hurtServer(level(server), level(server).damageSources().mobAttack(zombie), 1.0F);
			List<SmallFireball> fireballs = level(server).getEntitiesOfClass(SmallFireball.class, ghast.getBoundingBox().inflate(8.0));
			fireballs.forEach(Entity::discard);
			return !fireballs.isEmpty();
		}, "ghast guard should shoot a fireball at the attacker");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- helpers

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

	private void cleanup(UUID[] ids) {
		server(server -> {
			for (UUID id : ids) {
				remove(server, id);
			}
			for (ItemEntity item : level(server).getEntitiesOfClass(ItemEntity.class, player(server).getBoundingBox().inflate(16.0))) {
				item.discard();
			}
			return null;
		});
		context.waitTicks(5);
	}

	private static void remove(MinecraftServer server, UUID id) {
		Entity entity = server.overworld().getEntity(id);
		if (entity instanceof Mob mob && Pets.isPet(mob)) {
			mob.kill(level(server));
		} else if (entity != null) {
			entity.discard();
		}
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

	/** Uses the Collar on a mob, as the player's right click does. */
	private static void useCollar(MinecraftServer server, Mob mob) {
		ServerPlayer player = player(server);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.COLLAR, 4));
		UseEntityCallback.EVENT.invoker().interact(player, level(server), InteractionHand.MAIN_HAND, mob, null);
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
	}

	private static Mob pet(MinecraftServer server, EntityType<? extends Mob> type, double dx, double dz) {
		ServerPlayer player = player(server);
		Mob mob = type.create(player.level(), EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX() + dx, player.getY(), player.getZ() + dz, 180.0F, 0.0F);
		player.level().addFreshEntity(mob);
		Pets.makePet(mob, player);
		Pets.setOrder(mob, PetOrder.STAY);
		return mob;
	}

	private static Mob wild(MinecraftServer server, EntityType<? extends Mob> type, double dx, double dz, boolean ai) {
		ServerPlayer player = player(server);
		Mob mob = type.create(player.level(), EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX() + dx, player.getY(), player.getZ() + dz, 0.0F, 0.0F);
		mob.setNoAi(!ai);
		player.level().addFreshEntity(mob);
		return mob;
	}

	private static void grant(Mob pet, Object... nodeRanks) {
		PetData data = Pets.get(pet);
		Map<String, Integer> skills = new HashMap<>(data.skills());
		for (int i = 0; i < nodeRanks.length; i += 2) {
			skills.put((String) nodeRanks[i], (Integer) nodeRanks[i + 1]);
		}
		pet.setAttached(PetAttachments.PET, data.withSkills(skills));
		PetSkills.apply(pet, false);
		PetCooldowns.reset(pet);
	}

	private static boolean near(float value, float expected) {
		return Math.abs(value - expected) < 0.01F;
	}
}
