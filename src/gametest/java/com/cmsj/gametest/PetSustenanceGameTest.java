package com.cmsj.gametest;

import com.cmsj.client.screen.PetsScreen;
import com.cmsj.item.ModItems;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetPassives;
import com.cmsj.pet.kind.sustenance.ChickenKind;
import com.cmsj.pet.kind.sustenance.CowKind;
import com.cmsj.pet.kind.sustenance.PigKind;
import com.cmsj.pet.kind.sustenance.RabbitKind;
import com.cmsj.pet.kind.sustenance.SheepKind;
import com.cmsj.pet.roster.PetActionPayload;
import com.cmsj.pet.roster.PetRoster;
import com.cmsj.pet.skill.PetAbilities;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sustenance (passive) pets: capture only as babies, their own limits and tab, no fighting, monsters hunt them and
 * combat pets rush to help, production, and the 18 unique abilities.
 */
public class PetSustenanceGameTest implements FabricClientGameTest {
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

			captureAndLimits();
			huntAndProtect();
			production();
			cow();
			chicken();
			sheep();
			pig();
			rabbit();
			goat();
			context.runOnClient(minecraft -> {
				if (minecraft.gui.screen() instanceof PetsScreen screen) {
					screen.showTab(PetCategory.COMBAT);
				}
			});
		}
	}

	// ---------------------------------------------------------------- capture, limits, tabs

	private void captureAndLimits() {
		UUID[] cows = server(server -> {
			Mob adult = wild(server, EntityTypes.COW, 2.0, 4.0, false);
			Mob baby = wild(server, EntityTypes.COW, -2.0, 4.0, false);
			baby.setBaby(true);
			useCollar(server, adult);
			useCollar(server, baby);
			return new UUID[]{adult.getUUID(), baby.getUUID()};
		});
		check(server -> !Pets.isPet(mob(server, cows[0])), "an adult cow should refuse the collar");
		check(server -> {
			Mob baby = mob(server, cows[1]);
			return Pets.isPet(baby) && PetCategory.of(baby) == PetCategory.SUSTENANCE && PetSkills.tree(baby) == SkillTrees.COW
					&& SkillTrees.COW.sustenance();
		}, "a baby cow should become a sustenance pet with the cow tree");

		// Ten sustenance pets in the world; the 11th captured goes to storage. Combat pets keep their own count.
		server(server -> {
			for (int i = 0; i < 9; i++) {
				pet(server, i % 2 == 0 ? EntityTypes.CHICKEN : EntityTypes.RABBIT, -4.5 + i, 6.0);
			}
			pet(server, EntityTypes.WOLF, 4.0, 2.0);
			return null;
		});
		check(server -> PetRoster.activeCount(player(server), PetCategory.SUSTENANCE) == 10
				&& PetRoster.activeCount(player(server), PetCategory.COMBAT) == 1, "10 sustenance pets and 1 combat pet in the world");
		UUID eleventh = server(server -> {
			Mob baby = wild(server, EntityTypes.PIG, 0.0, 3.0, false);
			baby.setBaby(true);
			useCollar(server, baby);
			return baby.getUUID();
		});
		check(server -> PetRoster.find(player(server), eleventh).map(record -> record.stored()).orElse(false),
				"the 11th sustenance pet should be stored");
		check(server -> PetCategory.SUSTENANCE.maxActive() == 10 && PetCategory.SUSTENANCE.maxTotal() == 30
				&& PetCategory.COMBAT.maxActive() == 6 && PetCategory.COMBAT.maxTotal() == 20, "limits 10/30 and 6/20");

		context.waitTicks(20);
		context.takeScreenshot("sustenance_pets");
		context.runOnClient(minecraft -> ClientPlayNetworking.send(PetActionPayload.of(PetActionPayload.Action.OPEN)));
		context.waitForScreen(PetsScreen.class);
		context.runOnClient(minecraft -> ((PetsScreen) minecraft.gui.screen()).showTab(PetCategory.COMBAT));
		context.waitTicks(10);
		context.takeScreenshot("pets_tab_combat");
		context.runOnClient(minecraft -> ((PetsScreen) minecraft.gui.screen()).showTab(PetCategory.SUSTENANCE));
		context.waitTicks(10);
		context.takeScreenshot("pets_tab_sustenance");
		if (context.computeOnClient(minecraft -> PetsScreen.shownTab()) != PetCategory.SUSTENANCE) {
			throw new AssertionError("the sustenance tab should be open");
		}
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
			remove(server, cows[0]);
			return null;
		});
		context.waitTicks(5);
	}

	// ---------------------------------------------------------------- monsters and protection

	private void huntAndProtect() {
		run("gamemode creative @a"); // so the husk goes for the cow, not the player
		UUID[] ids = server(server -> {
			Mob cow = pet(server, EntityTypes.COW, 0.0, 4.0);
			Mob wolf = pet(server, EntityTypes.WOLF, 3.0, 2.0);
			Pets.setOrder(wolf, PetOrder.FOLLOW);
			Mob husk = wild(server, EntityTypes.HUSK, 0.0, 10.0, true);
			return new UUID[]{cow.getUUID(), wolf.getUUID(), husk.getUUID()};
		});
		context.waitTicks(40);
		check(server -> mob(server, ids[2]).getTarget() == mob(server, ids[0]), "a wild monster should hunt the passive pet");
		run("gamemode survival @a");
		check(server -> mob(server, ids[0]).getTarget() == null, "the passive pet never targets anything");
		check(server -> {
			Mob cow = mob(server, ids[0]);
			Mob husk = mob(server, ids[2]);
			Mob wolf = mob(server, ids[1]);
			wolf.setTarget(null);
			wolf.removeAllEffects();
			cow.hurtServer(level(server), level(server).damageSources().mobAttack(husk), 1.0F);
			MobEffectInstance speed = wolf.getEffect(MobEffects.SPEED);
			return speed != null && speed.getAmplifier() == 1 && wolf.getTarget() == husk;
		}, "combat pets should get Speed II and go for whoever hits a passive pet");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- production

	private void production() {
		UUID cow = server(server -> pet(server, EntityTypes.COW, 0.0, 3.0).getUUID());
		check(server -> {
			Mob pet = mob(server, cow);
			PetData before = Pets.get(pet);
			List<ItemStack> items = PetPassives.produce(level(server), pet);
			PetData after = Pets.get(pet);
			return items.stream().anyMatch(stack -> stack.is(Items.LEATHER)) && after.hunger() < before.hunger()
					&& (after.xp() > before.xp() || after.level() > before.level());
		}, "a production gives the cow's item, costs hunger and gives XP");
		check(server -> {
			Mob pet = mob(server, cow);
			grant(pet, "yield", 5, "rhythm", 3, "barn", 1);
			clearInventory(server);
			for (int i = 0; i < 40; i++) {
				PetPassives.produce(level(server), pet);
			}
			int leather = count(server, Items.LEATHER);
			// 1 leather + 50% chance of one more, 40 times: about 60.
			return PetPassives.produceTicks(pet) < PetPassives.PRODUCE_TICKS && leather >= 48 && leather <= 72;
		}, "yield, rhythm and barn: more items, faster, straight to the inventory");
		int before = server(server -> {
			Mob pet = mob(server, cow);
			Pets.setHunger(pet, 2.0F);
			return PetPassives.progress(pet);
		});
		context.waitTicks(41);
		check(server -> PetPassives.progress(mob(server, cow)) == before, "a hungry pet doesn't produce");
		cleanup(new UUID[]{cow});
	}

	// ---------------------------------------------------------------- cow

	private void cow() {
		UUID[] ids = server(server -> {
			Mob cow = pet(server, EntityTypes.COW, 0.0, 3.0);
			Mob wolf = pet(server, EntityTypes.WOLF, 2.0, 3.0);
			grant(cow, "enchanted_milk", 1, "sanctuary", 1, "herd_bond", 1, "inspire", 3);
			return new UUID[]{cow.getUUID(), wolf.getUUID()};
		});
		context.waitTicks(3);
		ItemStack milk = server(server -> {
			for (ItemEntity item : level(server).getEntitiesOfClass(ItemEntity.class, mob(server, ids[0]).getBoundingBox().inflate(3.0))) {
				if (item.getItem().is(Items.MILK_BUCKET) && item.getItem().has(DataComponents.ITEM_NAME)) {
					ItemStack stack = item.getItem().copy();
					item.discard();
					return stack;
				}
			}
			return ItemStack.EMPTY;
		});
		if (milk.isEmpty()) {
			throw new AssertionError("the cow should give enchanted milk");
		}
		check(server -> {
			ServerPlayer player = player(server);
			player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
			milk.copy().finishUsingItem(level(server), player);
			return !player.hasEffect(MobEffects.POISON) && player.hasEffect(MobEffects.REGENERATION) && player.hasEffect(MobEffects.ABSORPTION);
		}, "enchanted milk should clear poison and give regeneration and absorption");
		check(server -> {
			player(server).removeAllEffects();
			player(server).setHealth(10.0F);
			return near(PetPassives.xpMultiplier(mob(server, ids[1])), 1.3F);
		}, "inspire should give the wolf 30% more XP");
		context.waitTicks(CowKind.OUT_OF_COMBAT_TICKS + 45);
		check(server -> player(server).getHealth() > 10.0F, "sanctuary should heal the owner out of combat");
		check(server -> {
			Mob cow = mob(server, ids[0]);
			Mob wolf = mob(server, ids[1]);
			float wolfBefore = wolf.getHealth();
			float damage = PetAbilities.modifyDamage(cow, level(server), level(server).damageSources().generic(), 4.0F);
			return near(damage, 2.0F) && near(wolf.getHealth(), wolfBefore - 2.0F);
		}, "herd bond should share half the cow's damage with the combat pets");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- chicken

	private void chicken() {
		UUID chicken = server(server -> {
			Mob pet = pet(server, EntityTypes.CHICKEN, 0.0, 3.0);
			grant(pet, "golden_egg", 1, "sky_ride", 1, "phoenix", 1);
			return pet.getUUID();
		});
		check(server -> PetPassives.produce(level(server), mob(server, chicken)).stream()
				.anyMatch(stack -> stack.is(Items.GOLD_NUGGET) || stack.is(Items.GOLD_INGOT)), "golden egg should add gold to the production");
		server(server -> {
			player(server).removeAllEffects();
			ServerPlayer player = player(server);
			player.teleportTo(player.getX(), player.getY() + 12.0, player.getZ());
			return null;
		});
		context.waitTicks(15);
		check(server -> player(server).hasEffect(MobEffects.SLOW_FALLING), "sky ride should make the falling owner glide");
		context.waitTicks(60);
		server(server -> {
			PetDowned.goDown(mob(server, chicken));
			return null;
		});
		context.waitTicks(ChickenKind.PHOENIX_DELAY + 10);
		check(server -> !PetDowned.isDowned(mob(server, chicken)), "phoenix should get the chicken up after 10 s");
		cleanup(new UUID[]{chicken});
	}

	// ---------------------------------------------------------------- sheep

	private void sheep() {
		UUID[] ids = server(server -> {
			Sheep sheep = (Sheep) pet(server, EntityTypes.SHEEP, 0.0, 3.0);
			sheep.setColor(DyeColor.RED);
			grant(sheep, "endless_wool", 1, "wool_mantle", 1, "wool_cloud", 1);
			sheep.setSheared(true);
			return new UUID[]{sheep.getUUID(), wild(server, EntityTypes.HUSK, 1.5, 4.0, false).getUUID()};
		});
		check(server -> PetPassives.commonItem(mob(server, ids[0])) == Items.WOOL.pick(DyeColor.RED), "the sheep produces wool of its color");
		context.waitTicks(25);
		check(server -> !((Sheep) mob(server, ids[0])).isSheared(), "endless wool should grow back at once");
		check(server -> {
			ServerPlayer player = player(server);
			player.setHealth(player.getMaxHealth());
			SheepKind.resetMantle(player);
			player.hurtServer(level(server), level(server).damageSources().generic(), 4.0F);
			boolean absorbed = player.getHealth() == player.getMaxHealth();
			player.hurtServer(level(server), level(server).damageSources().generic(), 4.0F);
			boolean secondHurts = player.getHealth() < player.getMaxHealth();
			player.setHealth(player.getMaxHealth());
			return absorbed && secondHurts;
		}, "wool mantle should negate one hit, then recharge");
		check(server -> {
			Mob sheep = mob(server, ids[0]);
			Mob husk = mob(server, ids[1]);
			sheep.hurtServer(level(server), level(server).damageSources().mobAttack(husk), 1.0F);
			return husk.hasEffect(MobEffects.BLINDNESS) && husk.hasEffect(MobEffects.SLOWNESS) && sheep.hasEffect(MobEffects.INVISIBILITY);
		}, "wool cloud should blind the attacker and hide the sheep");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- pig

	private void pig() {
		UUID pig = server(server -> {
			Mob pet = pet(server, EntityTypes.PIG, 0.0, 3.0);
			grant(pet, "truffle", 1, "full_belly", 1, "steed", 1);
			pet.setBaby(false);
			player(server).getFoodData().setFoodLevel(1);
			return pet.getUUID();
		});
		check(server -> PetPassives.produce(level(server), mob(server, pig)).size() >= 2, "truffle hunter should dig up an extra item");
		context.waitTicks(25);
		check(server -> player(server).getFoodData().getFoodLevel() >= PigKind.FULL_BELLY_MIN_FOOD, "full belly keeps the owner fed");
		check(server -> player(server).startRiding(mob(server, pig), true, false), "the owner should ride the pig");
		context.waitTicks(25);
		check(server -> {
			MobEffectInstance speed = mob(server, pig).getEffect(MobEffects.SPEED);
			ServerPlayer player = player(server);
			player.setHealth(player.getMaxHealth());
			player.hurtServer(level(server), level(server).damageSources().generic(), 4.0F);
			boolean guarded = player.getHealth() == player.getMaxHealth();
			player.stopRiding();
			return speed != null && speed.getAmplifier() == 1 && guarded;
		}, "steed: Speed II while ridden and one hit on the rider negated");
		cleanup(new UUID[]{pig});
	}

	// ---------------------------------------------------------------- rabbit

	private void rabbit() {
		UUID[] ids = server(server -> {
			Mob rabbit = pet(server, EntityTypes.RABBIT, 0.0, 3.0);
			grant(rabbit, "burrow", 1, "lucky_foot", 1, "blink", 1);
			Mob wolf = pet(server, EntityTypes.WOLF, 2.0, 3.0);
			return new UUID[]{rabbit.getUUID(), wolf.getUUID(), wild(server, EntityTypes.HUSK, 10.0, 12.0, false).getUUID()};
		});
		check(server -> {
			Mob rabbit = mob(server, ids[0]);
			PetPassives.produce(level(server), rabbit);
			boolean stored = RabbitKind.burrow(rabbit).stream().anyMatch(stack -> stack.is(Items.RABBIT_HIDE));
			boolean opened = RabbitKind.openBurrow(player(server), rabbit) && player(server).containerMenu instanceof ChestMenu;
			player(server).closeContainer();
			return stored && opened;
		}, "burrow: productions go to the rabbit's chest, which the owner can open");
		context.waitTicks(45);
		check(server -> player(server).hasEffect(MobEffects.LUCK) && player(server).hasEffect(MobEffects.JUMP_BOOST), "rabbit's foot gives Luck and Jump Boost");
		check(server -> {
			Mob wolf = mob(server, ids[1]);
			Mob husk = mob(server, ids[2]);
			int lucky = 0;
			for (int i = 0; i < 400; i++) {
				husk.teleportTo(wolf.getX(), wolf.getY(), wolf.getZ() + 1.0);
				if (RabbitKind.luckyLoot(level(server).damageSources().mobAttack(wolf), husk)) {
					lucky++;
				}
			}
			husk.teleportTo(wolf.getX() + 8.0, wolf.getY(), wolf.getZ() + 9.0);
			return lucky > 50 && lucky < 160;
		}, "about 25% of kills near the rabbit should drop double loot");
		check(server -> {
			Mob rabbit = mob(server, ids[0]);
			Mob husk = mob(server, ids[2]);
			rabbit.teleportTo(rabbit.getX() + 12.0, rabbit.getY(), rabbit.getZ() + 8.0);
			rabbit.hurtServer(level(server), level(server).damageSources().mobAttack(husk), 1.0F);
			return rabbit.distanceTo(player(server)) < 3.0F && rabbit.hasEffect(MobEffects.INVISIBILITY);
		}, "blink should take the hurt rabbit next to the owner, invisible");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- goat

	private void goat() {
		UUID[] ids = server(server -> {
			Mob goat = pet(server, EntityTypes.GOAT, 0.0, 3.0);
			grant(goat, "shepherd", 1, "war_horn", 1, "mountain_feet", 1);
			Mob cow = pet(server, EntityTypes.COW, 1.5, 3.0);
			Mob wolf = pet(server, EntityTypes.WOLF, -2.0, 3.0);
			Pets.setOrder(wolf, PetOrder.FOLLOW);
			return new UUID[]{goat.getUUID(), cow.getUUID(), wolf.getUUID(), wild(server, EntityTypes.HUSK, -2.0, 9.0, false).getUUID()};
		});
		context.waitTicks(41);
		check(server -> PetPassives.progress(mob(server, ids[1])) >= 60, "shepherd should double the cow's production pace");
		server(server -> {
			mob(server, ids[2]).setTarget((LivingEntity) server.overworld().getEntity(ids[3]));
			return null;
		});
		context.waitTicks(25);
		check(server -> {
			MobEffectInstance strength = mob(server, ids[2]).getEffect(MobEffects.STRENGTH);
			return strength != null && strength.getAmplifier() == 1 && mob(server, ids[2]).hasEffect(MobEffects.RESISTANCE);
		}, "war horn should give the fighting pets Strength II and Resistance");
		check(server -> {
			Mob goat = mob(server, ids[0]);
			Mob husk = mob(server, ids[3]);
			float health = goat.getHealth();
			goat.hurtServer(level(server), level(server).damageSources().fall(), 10.0F);
			boolean noFall = goat.getHealth() == health;
			husk.teleportTo(goat.getX() + 1.0, goat.getY(), goat.getZ());
			husk.setDeltaMovement(Vec3.ZERO);
			goat.hurtServer(level(server), level(server).damageSources().mobAttack(husk), 1.0F);
			return noFall && goat.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 1.0
					&& husk.getDeltaMovement().horizontalDistance() > 0.3;
		}, "mountain feet: no fall damage, no knockback, attackers thrown back");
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

	private static void clearInventory(MinecraftServer server) {
		player(server).getInventory().clearContent();
	}

	private static int count(MinecraftServer server, Item item) {
		return player(server).getInventory().getNonEquipmentItems().stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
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
		PetPassives.resetTimers(pet);
	}

	private static boolean near(float value, float expected) {
		return Math.abs(value - expected) < 0.01F;
	}

	@SuppressWarnings("unused")
	private static BlockPos below(ServerPlayer player) {
		return player.blockPosition().below();
	}
}
