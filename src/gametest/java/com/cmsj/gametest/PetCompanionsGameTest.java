package com.cmsj.gametest;

import com.cmsj.item.ModItems;
import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetPassives;
import com.cmsj.pet.kind.sustenance.ArmadilloKind;
import com.cmsj.pet.kind.sustenance.CatKind;
import com.cmsj.pet.kind.sustenance.MooshroomKind;
import com.cmsj.pet.skill.PetAbilities;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.LandOnOwnersShoulderGoal;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The second sustenance batch: sniffer, cat, axolotl, armadillo, mooshroom and parrot. */
public class PetCompanionsGameTest implements FabricClientGameTest {
	private static final List<EntityType<? extends Mob>> BATCH = List.of(EntityTypes.SNIFFER, EntityTypes.CAT, EntityTypes.AXOLOTL,
			EntityTypes.ARMADILLO, EntityTypes.MOOSHROOM, EntityTypes.PARROT);
	/** Ids of the trees under test: the trees load with the data packs, after this class. */
	private static final List<String> TREES = List.of("sniffer", "cat", "axolotl", "armadillo",
			"mooshroom", "parrot");
	private static final List<Item> PRODUCE = List.of(Items.TORCHFLOWER_SEEDS, Items.STRING, Items.CLAY_BALL, Items.ARMADILLO_SCUTE,
			Items.RED_MUSHROOM, Items.FEATHER);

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
			sniffer();
			cat();
			axolotl();
			armadillo();
			mooshroom();
			parrot();
		}
	}

	// ---------------------------------------------------------------- capture

	private void capture() {
		UUID[] ids = server(server -> {
			Mob wildParrot = wild(server, EntityTypes.PARROT, 2.0, 4.0);
			Mob tamedParrot = wild(server, EntityTypes.PARROT, -2.0, 4.0);
			((TamableAnimal) tamedParrot).tame(player(server));
			Mob adultCat = wild(server, EntityTypes.CAT, 3.0, 6.0);
			Mob kitten = wild(server, EntityTypes.CAT, -3.0, 6.0);
			kitten.setBaby(true);
			for (Mob mob : List.of(wildParrot, tamedParrot, adultCat, kitten)) {
				useCollar(server, mob);
			}
			return new UUID[]{wildParrot.getUUID(), tamedParrot.getUUID(), adultCat.getUUID(), kitten.getUUID()};
		});
		check(server -> !Pets.isPet(mob(server, ids[0])) && !Pets.isPet(mob(server, ids[2])), "a wild parrot and an adult cat should refuse the collar");
		check(server -> Pets.isPet(mob(server, ids[1])) && Pets.isPet(mob(server, ids[3])), "a tamed parrot and a kitten should accept the collar");
		context.waitTicks(25);
		check(server -> ((TamableAnimal) mob(server, ids[3])).isOwnedBy(player(server)), "a pet kitten should be tamed by its owner");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- the batch

	private void batch() {
		Map<EntityType<?>, UUID> pets = new HashMap<>();
		for (int i = 0; i < BATCH.size(); i++) {
			EntityType<? extends Mob> type = BATCH.get(i);
			int index = i;
			check(server -> BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type).is(Pets.CAPTURABLE), type + " should be capturable");
			pets.put(type, server(server -> pet(server, type, -5.0 + index * 2.0, 5.0).getUUID()));
		}
		context.waitTicks(40);
		context.takeScreenshot("companions_pets");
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
			check(server -> {
				Item produced = PetPassives.commonItem(mob(server, id));
				return produced == item || type == EntityTypes.SNIFFER && produced == Items.PITCHER_POD;
			}, type + " should produce " + item);
		}

		// No bucket for the axolotl, no shears for the mooshroom: either would take the pet out of the world.
		check(server -> {
			ServerPlayer player = player(server);
			Mob axolotl = mob(server, pets.get(EntityTypes.AXOLOTL));
			Mob mooshroom = mob(server, pets.get(EntityTypes.MOOSHROOM));
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
			boolean bucket = UseEntityCallback.EVENT.invoker().interact(player, level(server), InteractionHand.MAIN_HAND, axolotl, null).consumesAction();
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
			boolean shears = UseEntityCallback.EVENT.invoker().interact(player, level(server), InteractionHand.MAIN_HAND, mooshroom, null).consumesAction();
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			return !bucket && !shears;
		}, "a pet axolotl can't be bucketed and a pet mooshroom can't be sheared");
		check(server -> ((MobAccessor) mob(server, pets.get(EntityTypes.PARROT))).cmsj$getGoalSelector().getAvailableGoals().stream()
				.noneMatch(goal -> goal.getGoal() instanceof LandOnOwnersShoulderGoal), "a pet parrot should not land on the shoulder");
		check(server -> {
			ServerPlayer player = player(server);
			player.setSprinting(true);
			boolean scared = ((Armadillo) mob(server, pets.get(EntityTypes.ARMADILLO))).isScaredBy(player);
			player.setSprinting(false);
			return !scared;
		}, "a pet armadillo should not be scared of its owner");
		cleanup(pets.values().toArray(UUID[]::new));
	}

	// ---------------------------------------------------------------- sniffer

	private void sniffer() {
		UUID id = server(server -> {
			Mob pet = pet(server, EntityTypes.SNIFFER, 0.0, 4.0);
			grant(pet, "ancient_dig", 1, "dig_buddy", 1, "ancient_bulk", 1);
			return pet.getUUID();
		});
		check(server -> {
			Mob pet = mob(server, id);
			boolean sherd = false;
			for (int i = 0; i < 30 && !sherd; i++) {
				Pets.setHunger(pet, 20.0F);
				sherd = PetPassives.produce(level(server), pet).stream().anyMatch(stack -> stack.getItem().toString().contains("pottery_sherd"));
			}
			return sherd;
		}, "ancient dig should dig up pottery sherds");
		context.waitTicks(45);
		check(server -> player(server).hasEffect(MobEffects.HASTE), "dig buddy should give the owner Haste");
		check(server -> near(PetAbilities.modifyDamage(mob(server, id), level(server), level(server).damageSources().generic(), 10.0F), 7.5F),
				"ancient bulk should cut damage by 25%");
		cleanup(new UUID[]{id});
	}

	// ---------------------------------------------------------------- cat

	private void cat() {
		UUID[] ids = server(server -> {
			Mob pet = pet(server, EntityTypes.CAT, 0.0, 4.0);
			grant(pet, "hunter_gift", 1, "creeper_ward", 1, "nine_lives", 1);
			Creeper creeper = (Creeper) wild(server, EntityTypes.CREEPER, 5.0, 0.0);
			return new UUID[]{pet.getUUID(), creeper.getUUID()};
		});
		check(server -> PetPassives.produce(level(server), mob(server, ids[0])).size() >= 2, "hunter gift should add a gift to every production");
		check(server -> {
			Creeper creeper = (Creeper) mob(server, ids[1]);
			creeper.setTarget(player(server));
			creeper.setSwellDir(1);
			CatKind.creeperWard(level(server), mob(server, ids[0]));
			return creeper.getTarget() == null && creeper.getSwellDir() == -1;
		}, "creeper ward should calm a creeper going for the owner");
		check(server -> {
			Mob cat = mob(server, ids[0]);
			cat.hurtServer(level(server), level(server).damageSources().generic(), 1000.0F);
			return cat.isAlive() && !PetDowned.isDowned(cat) && near(cat.getHealth(), cat.getMaxHealth() * 0.5F);
		}, "nine lives should keep the cat standing with half its health");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- axolotl

	private void axolotl() {
		UUID id = server(server -> {
			Mob pet = pet(server, EntityTypes.AXOLOTL, 0.0, 3.0);
			grant(pet, "pearl_diver", 1, "tidal_blessing", 1, "hydrated", 1);
			pet.setAirSupply(10);
			return pet.getUUID();
		});
		BlockPos water = server(server -> player(server).blockPosition());
		BlockState before = server(server -> {
			BlockState state = level(server).getBlockState(water);
			level(server).setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
			return state;
		});
		context.waitTicks(45);
		check(server -> player(server).hasEffect(MobEffects.WATER_BREATHING) && player(server).hasEffect(MobEffects.DOLPHINS_GRACE),
				"tidal blessing should help the owner in water");
		check(server -> ((Axolotl) mob(server, id)).getAirSupply() > 1000, "hydrated should keep the axolotl moist on land");
		context.takeScreenshot("companions_axolotl");
		server(server -> {
			level(server).setBlockAndUpdate(water, before);
			return null;
		});
		cleanup(new UUID[]{id});
	}

	// ---------------------------------------------------------------- armadillo

	private void armadillo() {
		UUID[] ids = server(server -> {
			Mob pet = pet(server, EntityTypes.ARMADILLO, 0.0, 3.0);
			grant(pet, "armor_smith", 1, "shell_guard", 1, "spiked_shell", 1);
			return new UUID[]{pet.getUUID(), victim(server, EntityTypes.VINDICATOR, 2.0, 4.0).getUUID()};
		});
		check(server -> {
			ServerPlayer player = player(server);
			ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
			chest.setDamageValue(100);
			player.setItemSlot(EquipmentSlot.CHEST, chest);
			Pets.setHunger(mob(server, ids[0]), 20.0F);
			PetPassives.produce(level(server), mob(server, ids[0]));
			int damage = player.getItemBySlot(EquipmentSlot.CHEST).getDamageValue();
			player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			return damage == 100 - Math.round(chest.getMaxDamage() * ArmadilloKind.ARMOR_SMITH_SHARE);
		}, "armor smith should mend the owner's worn armor");
		check(server -> {
			ServerPlayer player = player(server);
			player.setHealth(6.0F);
			player.hurtServer(level(server), level(server).damageSources().mobAttack(mob(server, ids[1])), 1.0F);
			MobEffectInstance resistance = player.getEffect(MobEffects.RESISTANCE);
			player.setHealth(player.getMaxHealth());
			player.removeAllEffects();
			return resistance != null && resistance.getAmplifier() == 1;
		}, "shell guard should protect the owner at low health");
		check(server -> {
			LivingEntity attacker = mob(server, ids[1]);
			mob(server, ids[0]).hurtServer(level(server), level(server).damageSources().mobAttack(attacker), 1.0F);
			return attacker.getHealth() < attacker.getMaxHealth();
		}, "spiked shell should hurt melee attackers");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- mooshroom

	private void mooshroom() {
		UUID[] ids = server(server -> {
			Mob pet = pet(server, EntityTypes.MOOSHROOM, 0.0, 3.0);
			grant(pet, "suspicious_stew", 1, "mushroom_feast", 1, "spore_cloud", 1);
			Mob friend = pet(server, EntityTypes.SNIFFER, 2.0, 3.0);
			Pets.setHunger(friend, 5.0F);
			return new UUID[]{pet.getUUID(), friend.getUUID(), victim(server, EntityTypes.VINDICATOR, 1.0, 5.0).getUUID()};
		});
		check(server -> {
			ItemStack stew = MooshroomKind.suspiciousStew(mob(server, ids[0]));
			var effects = stew.get(DataComponents.SUSPICIOUS_STEW_EFFECTS);
			return stew.is(Items.SUSPICIOUS_STEW) && effects != null && !effects.effects().isEmpty();
		}, "suspicious stew should carry an effect");
		context.waitTicks(MooshroomKind.MUSHROOM_FEAST_INTERVAL + 10);
		check(server -> Pets.getHunger(mob(server, ids[1])) > 5.0F, "mushroom feast should feed the pets around");
		check(server -> {
			LivingEntity attacker = mob(server, ids[2]);
			mob(server, ids[0]).hurtServer(level(server), level(server).damageSources().mobAttack(attacker), 1.0F);
			return attacker.hasEffect(MobEffects.NAUSEA) && attacker.hasEffect(MobEffects.POISON);
		}, "spore cloud should sicken the attacker");
		context.takeScreenshot("companions_spores");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- parrot

	private void parrot() {
		UUID[] ids = server(server -> {
			Mob pet = pet(server, EntityTypes.PARROT, 0.0, 3.0);
			grant(pet, "pirate_loot", 1, "lookout", 1, "evasive_flight", 1);
			return new UUID[]{pet.getUUID(), victim(server, EntityTypes.VINDICATOR, 4.0, 6.0).getUUID()};
		});
		check(server -> PetPassives.produce(level(server), mob(server, ids[0])).size() >= 2, "pirate loot should add a treasure to every production");
		context.waitTicks(45);
		check(server -> mob(server, ids[1]).hasEffect(MobEffects.GLOWING), "lookout should make monsters near the owner glow");
		check(server -> {
			Mob parrot = mob(server, ids[0]);
			var source = level(server).damageSources().mobAttack(mob(server, ids[1]));
			parrot.setOnGround(true);
			for (int i = 0; i < 30; i++) {
				if (!ServerLivingEntityEvents.ALLOW_DAMAGE.invoker().allowDamage(parrot, source, 1.0F)) {
					return false;
				}
			}
			parrot.setOnGround(false);
			int dodged = 0;
			for (int i = 0; i < 50; i++) {
				if (!ServerLivingEntityEvents.ALLOW_DAMAGE.invoker().allowDamage(parrot, source, 1.0F)) {
					dodged++;
				}
			}
			return dodged > 5 && dodged < 45;
		}, "evasive flight should dodge some attacks only in the air");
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
