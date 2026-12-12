package com.cmsj.gametest;

import com.cmsj.item.ModItems;
import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetPassives;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The third sustenance batch: ocelot, panda, frog, turtle and bat. */
public class PetPassivesBatch5GameTest implements FabricClientGameTest {
	private static final List<EntityType<? extends Mob>> BATCH = List.of(EntityTypes.OCELOT, EntityTypes.PANDA, EntityTypes.FROG,
			EntityTypes.TURTLE, EntityTypes.BAT);
	private static final List<String> TREES = List.of("ocelot", "panda", "frog", "turtle", "bat");
	private static final List<Item> PRODUCE = List.of(Items.COCOA_BEANS, Items.BAMBOO, Items.SLIME_BALL, Items.SEAGRASS, Items.BONE_MEAL);

	private TestSingleplayerContext sp;
	private ClientGameTestContext context;

	@Override
	public void runTest(ClientGameTestContext context) {
		this.context = context;
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			this.sp = singleplayer;
			run("time set day");
			run("weather clear");
			run("gamerule spawn_mobs false");
			run("gamerule spawn_phantoms false");
			run("difficulty easy");
			run("gamemode survival @a");
			context.waitTicks(20);
			context.getInput().lookAt(0.0F, 25.0F);

			capture();
			batch();
			ocelot();
			panda();
			frog();
			turtle();
			bat();
			follow();
		}
	}

	// ---------------------------------------------------------------- capture

	private void capture() {
		UUID[] ids = server(server -> {
			Mob frog = wild(server, EntityTypes.FROG, 2.0, 4.0);
			Mob bat = wild(server, EntityTypes.BAT, -2.0, 4.0);
			Mob adultPanda = wild(server, EntityTypes.PANDA, 4.0, 6.0);
			Mob adultTurtle = wild(server, EntityTypes.TURTLE, -4.0, 6.0);
			Mob adultOcelot = wild(server, EntityTypes.OCELOT, 6.0, 8.0);
			Mob babyPanda = wild(server, EntityTypes.PANDA, -6.0, 8.0);
			babyPanda.setBaby(true);
			Mob babyTurtle = wild(server, EntityTypes.TURTLE, 8.0, 10.0);
			babyTurtle.setBaby(true);
			Mob babyOcelot = wild(server, EntityTypes.OCELOT, -8.0, 10.0);
			babyOcelot.setBaby(true);
			List<Mob> all = List.of(frog, bat, adultPanda, adultTurtle, adultOcelot, babyPanda, babyTurtle, babyOcelot);
			all.forEach(mob -> useCollar(server, mob));
			return all.stream().map(Entity::getUUID).toArray(UUID[]::new);
		});
		check(server -> Pets.isPet(mob(server, ids[0])) && Pets.isPet(mob(server, ids[1])),
				"a frog and a bat, which have no young, should accept the collar as adults");
		check(server -> !Pets.isPet(mob(server, ids[2])) && !Pets.isPet(mob(server, ids[3])) && !Pets.isPet(mob(server, ids[4])),
				"an adult panda, turtle and ocelot should refuse the collar");
		check(server -> Pets.isPet(mob(server, ids[5])) && Pets.isPet(mob(server, ids[6])) && Pets.isPet(mob(server, ids[7])),
				"a baby panda, turtle and ocelot should accept the collar");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- the batch

	private void batch() {
		Map<EntityType<?>, UUID> pets = new HashMap<>();
		for (int i = 0; i < BATCH.size(); i++) {
			EntityType<? extends Mob> type = BATCH.get(i);
			int index = i;
			check(server -> BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type).is(Pets.CAPTURABLE), type + " should be capturable");
			pets.put(type, server(server -> pet(server, type, -5.0 + index * 2.5, 5.0).getUUID()));
		}
		context.waitTicks(40);
		context.takeScreenshot("passives_batch5_pets");
		for (int i = 0; i < BATCH.size(); i++) {
			EntityType<? extends Mob> type = BATCH.get(i);
			String treeId = TREES.get(i);
			SkillTree tree = SkillTrees.get(treeId);
			Item item = PRODUCE.get(i);
			UUID id = pets.get(type);
			check(server -> {
				Mob pet = mob(server, id);
				return pet.isAlive() && PetCategory.of(pet) == PetCategory.SUSTENANCE && PetSkills.tree(pet).id().equals(treeId) && tree.sustenance()
						&& tree.nodes().stream().filter(node -> node.tier() == 3).count() == 3;
			}, type + " should be a sustenance pet with its own tree");
			check(server -> PetPassives.commonItem(mob(server, id)) == item, type + " should produce " + item);
		}
		check(server -> {
			Item froglight = new com.cmsj.pet.kind.sustenance.FrogKind().rare(mob(server, pets.get(EntityTypes.FROG))).getItem();
			return froglight == Items.OCHRE_FROGLIGHT || froglight == Items.VERDANT_FROGLIGHT || froglight == Items.PEARLESCENT_FROGLIGHT;
		}, "a frog's rare product should be a froglight");
		cleanup(pets.values().toArray(UUID[]::new));
	}

	// ---------------------------------------------------------------- ocelot

	private void ocelot() {
		UUID[] ids = server(server -> {
			Mob pet = pet(server, EntityTypes.OCELOT, 0.0, 3.0);
			grant(pet, "jungle_forager", 1, "silent_stride", 1, "feline_dodge", 1);
			return new UUID[]{pet.getUUID()};
		});
		context.waitTicks(30);
		check(server -> player(server).hasEffect(MobEffects.SPEED), "silent stride should give the owner Speed");
		check(server -> {
			Mob ocelot = mob(server, ids[0]);
			return ((MobAccessor) ocelot).cmsj$getGoalSelector().getAvailableGoals().stream()
					.noneMatch(goal -> goal.getGoal() instanceof net.minecraft.world.entity.ai.goal.AvoidEntityGoal);
		}, "a pet ocelot should not run from people");
		check(server -> {
			Mob ocelot = mob(server, ids[0]);
			Mob attacker = wild(server, EntityTypes.ZOMBIE, 5.0, 5.0);
			int dodged = 0;
			for (int i = 0; i < 200; i++) {
				ocelot.setHealth(ocelot.getMaxHealth());
				ocelot.damageCooldownTime = 0;
				float before = ocelot.getHealth();
				ocelot.hurtServer(level(server), level(server).damageSources().mobAttack(attacker), 1.0F);
				if (ocelot.getHealth() == before) {
					dodged++;
				}
			}
			attacker.discard();
			return dodged > 30 && dodged < 90;
		}, "feline dodge should avoid some attacks (about 30%)");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- panda

	private void panda() {
		UUID[] ids = server(server -> {
			Mob pet = pet(server, EntityTypes.PANDA, 0.0, 3.0);
			grant(pet, "bamboo_feast", 1, "calming_presence", 1, "plush_fur", 1);
			player(server).setHealth(10.0F);
			return new UUID[]{pet.getUUID()};
		});
		context.waitTicks(50);
		check(server -> player(server).hasEffect(MobEffects.REGENERATION), "calming presence should regenerate a hurt owner");
		check(server -> {
			Mob panda = mob(server, ids[0]);
			panda.setHealth(panda.getMaxHealth());
			panda.damageCooldownTime = 0;
			panda.hurtServer(level(server), level(server).damageSources().generic(), 6.0F);
			return near(panda.getMaxHealth() - panda.getHealth(), 4.2F);
		}, "thick fur should cut the damage the panda takes by 30%");
		check(server -> {
			List<ItemStack> items = PetPassives.produce(level(server), mob(server, ids[0]));
			return items.stream().filter(stack -> stack.is(Items.BAMBOO)).mapToInt(ItemStack::getCount).sum() >= 6;
		}, "bamboo feast should add bamboo to every production");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- frog

	private void frog() {
		UUID[] ids = server(server -> {
			Mob pet = pet(server, EntityTypes.FROG, 0.0, 3.0);
			grant(pet, "swamp_forager", 1, "frog_leap", 1, "amphibious", 1);
			return new UUID[]{pet.getUUID()};
		});
		context.waitTicks(30);
		check(server -> player(server).hasEffect(MobEffects.JUMP_BOOST), "frog leap should give the owner Jump Boost");
		check(server -> {
			Mob frog = mob(server, ids[0]);
			frog.setHealth(frog.getMaxHealth());
			frog.damageCooldownTime = 0;
			float before = frog.getHealth();
			frog.hurtServer(level(server), level(server).damageSources().fall(), 4.0F);
			frog.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
			return frog.getHealth() == before && !frog.hasEffect(MobEffects.POISON);
		}, "amphibious should make the frog immune to falls and poison");
		// Small slimes and magma cubes are frog food, unless somebody owns them.
		check(server -> {
			Mob wildSlime = wild(server, EntityTypes.SLIME, 3.0, 3.0);
			((net.minecraft.world.entity.monster.cubemob.Slime) wildSlime).setSize(1, false);
			Mob petSlime = pet(server, EntityTypes.MAGMA_CUBE, -3.0, 3.0);
			((net.minecraft.world.entity.monster.cubemob.MagmaCube) petSlime).setSize(1, false);
			boolean result = net.minecraft.world.entity.animal.frog.Frog.canEat(wildSlime) && !net.minecraft.world.entity.animal.frog.Frog.canEat(petSlime);
			wildSlime.discard();
			petSlime.discard();
			return result;
		}, "a frog should eat a wild small slime but not a pet one");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- turtle

	private void turtle() {
		UUID[] ids = server(server -> {
			Mob pet = pet(server, EntityTypes.TURTLE, 0.0, 3.0);
			grant(pet, "egg_layer", 1, "breath_guard", 1, "hardshell", 1);
			return new UUID[]{pet.getUUID()};
		});
		check(server -> {
			Mob turtle = mob(server, ids[0]);
			turtle.setHealth(turtle.getMaxHealth());
			turtle.damageCooldownTime = 0;
			turtle.hurtServer(level(server), level(server).damageSources().generic(), 5.0F);
			return near(turtle.getMaxHealth() - turtle.getHealth(), 3.0F);
		}, "hardshell should cut the damage the turtle takes by 40%");
		check(server -> ((MobAccessor) mob(server, ids[0])).cmsj$getGoalSelector().getAvailableGoals().stream()
				.noneMatch(goal -> goal.getGoal().getClass().getSimpleName().equals("TurtleGoHomeGoal")), "a pet turtle should not head for its home beach");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- bat

	private void bat() {
		UUID[] ids = server(server -> {
			Mob pet = pet(server, EntityTypes.BAT, 0.0, 3.0);
			grant(pet, "cave_forager", 1, "night_sight", 1, "nocturnal", 1);
			return new UUID[]{pet.getUUID()};
		});
		context.waitTicks(70);
		check(server -> player(server).hasEffect(MobEffects.NIGHT_VISION), "night sight should give the owner Night Vision");
		run("time set midnight");
		context.waitTicks(2);
		check(server -> {
			Mob bat = mob(server, ids[0]);
			bat.setHealth(bat.getMaxHealth());
			bat.damageCooldownTime = 0;
			bat.hurtServer(level(server), level(server).damageSources().generic(), 2.0F);
			return near(bat.getMaxHealth() - bat.getHealth(), 1.2F);
		}, "nocturnal should cut the damage the bat takes at night by 40%");
		run("time set day");

		// Far from the owner it is brought back, and nearby it follows.
		server(server -> {
			Mob bat = mob(server, ids[0]);
			Pets.setOrder(bat, PetOrder.FOLLOW);
			bat.snapTo(player(server).getX() + 60.0, player(server).getY() + 2.0, player(server).getZ(), 0.0F, 0.0F);
			return null;
		});
		context.waitTicks(20);
		check(server -> mob(server, ids[0]).distanceTo(player(server)) < 8.0F, "a pet bat far from its owner should be brought back");
		server(server -> {
			Mob bat = mob(server, ids[0]);
			((Bat) bat).setResting(true);
			bat.snapTo(player(server).getX() + 20.0, player(server).getY() + 2.0, player(server).getZ(), 0.0F, 0.0F);
			return null;
		});
		context.waitTicks(200);
		check(server -> mob(server, ids[0]).distanceTo(player(server)) < 10.0F, "a pet bat should fly to its owner");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- following

	private void follow() {
		Map<EntityType<? extends Mob>, UUID> pets = new HashMap<>();
		for (EntityType<? extends Mob> type : List.of(EntityTypes.OCELOT, EntityTypes.PANDA, EntityTypes.FROG, EntityTypes.TURTLE)) {
			pets.put(type, server(server -> {
				Mob pet = pet(server, type, 0.0, 0.0);
				Pets.setOrder(pet, PetOrder.FOLLOW);
				ServerPlayer player = player(server);
				pet.snapTo(player.getX() + 13.0, player.getY(), player.getZ() + (type == EntityTypes.OCELOT ? 0.0 : type == EntityTypes.PANDA ? 3.0 : type == EntityTypes.FROG ? -3.0 : 6.0), 0.0F, 0.0F);
				return pet.getUUID();
			}));
		}
		context.waitTicks(400);
		for (var entry : pets.entrySet()) {
			// A turtle is slow on land, even as a pet (it comes back by teleport when it falls far behind): it only has to be closing in.
			float reach = entry.getKey() == EntityTypes.TURTLE ? 12.0F : 9.0F;
			check(server -> mob(server, entry.getValue()).distanceTo(player(server)) < reach, "a pet " + entry.getKey() + " should follow its owner");
		}
		cleanup(pets.values().toArray(UUID[]::new));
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
				Entity entity = server.overworld().getEntity(id);
				if (entity instanceof Mob mob && Pets.isPet(mob)) {
					mob.kill(level(server));
				} else if (entity != null) {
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
		Pets.setHunger(mob, 20.0F);
		return mob;
	}

	private static Mob wild(MinecraftServer server, EntityType<? extends Mob> type, double dx, double dz) {
		ServerPlayer player = player(server);
		Mob mob = type.create(player.level(), EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX() + dx, player.getY(), player.getZ() + dz, 0.0F, 0.0F);
		mob.setNoAi(true);
		player.level().addFreshEntity(mob);
		return mob;
	}

	/** A wild enemy that stands still. */
	private static Mob victim(MinecraftServer server, EntityType<? extends Mob> type, double dx, double dz) {
		return wild(server, type, dx, dz);
	}

	private static void grant(Mob pet, Object... nodeRanks) {
		PetData data = Pets.get(pet);
		Map<String, Integer> skills = new HashMap<>(data.skills());
		for (int i = 0; i < nodeRanks.length; i += 2) {
			skills.put((String) nodeRanks[i], (Integer) nodeRanks[i + 1]);
		}
		pet.setAttached(PetAttachments.PET, data.withSkills(skills));
		PetSkills.apply(pet, false);
		PetPassives.resetTimers(pet);
	}

	private static boolean near(float value, float expected) {
		return Math.abs(value - expected) < 0.01F;
	}
}
