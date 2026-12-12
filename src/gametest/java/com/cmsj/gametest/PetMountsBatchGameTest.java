package com.cmsj.gametest;

import com.cmsj.item.CollarTier;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetMounts;
import com.cmsj.pet.level.PetProfiles;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The second batch, mounts: trader llama, skeleton horse, zombie horse, camel husk, strider, nautilus and zombie nautilus. */
public class PetMountsBatchGameTest implements FabricClientGameTest {
	private static final List<EntityType<? extends Mob>> BATCH = List.of(EntityTypes.TRADER_LLAMA, EntityTypes.SKELETON_HORSE,
			EntityTypes.ZOMBIE_HORSE, EntityTypes.CAMEL_HUSK, EntityTypes.STRIDER, EntityTypes.NAUTILUS, EntityTypes.ZOMBIE_NAUTILUS);
	private static final List<String> TREES = List.of("trader_llama", "skeleton_horse", "zombie_horse", "camel_husk", "strider",
			"nautilus", "zombie_nautilus");
	private static final float HIT = 4.0F;
	private static final float EPSILON = 0.05F;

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
			run("difficulty easy");
			run("gamemode creative @a");
			context.waitTicks(20);

			batch();
			traderLlama();
			skeletonHorse();
			zombieHorse();
			camelHusk();
			strider();
			nautilus();
			zombieNautilus();
		}
	}

	// ---------------------------------------------------------------- the batch

	private void batch() {
		for (int i = 0; i < BATCH.size(); i++) {
			EntityType<? extends Mob> type = BATCH.get(i);
			String treeId = TREES.get(i);
			SkillTree tree = SkillTrees.get(treeId);
			check(server -> BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type).is(Pets.CAPTURABLE) && PetProfiles.get(type).collar() == CollarTier.LEATHER,
					type + " should be capturable with the leather collar");
			UUID id = server(server -> pet(server, type, 0.0, 3.0).getUUID());
			check(server -> {
				Mob pet = mob(server, id);
				return pet.isAlive() && PetCategory.of(pet) == PetCategory.MOUNT && PetSkills.tree(pet).id().equals(treeId)
						&& tree.nodes().stream().filter(node -> node.tier() == 3).count() == 3;
			}, type + " should be a mount pet with its own tree");
			cleanup(new UUID[]{id});
		}
	}

	// ---------------------------------------------------------------- trader llama

	private void traderLlama() {
		UUID[] ids = server(server -> {
			Mob llama = pet(server, EntityTypes.TRADER_LLAMA, 0.0, 3.0);
			only(llama, "merchant_bag");
			Mob guard = pet(server, EntityTypes.ZOMBIE, 3.0, 3.0);
			Mob raider = victim(server, EntityTypes.VINDICATOR, 0.0, 6.0);
			return new UUID[]{llama.getUUID(), guard.getUUID(), raider.getUUID()};
		});
		context.waitTicks(2);
		check(server -> !mob(server, ids[0]).getItemBySlot(EquipmentSlot.SADDLE).isEmpty(), "a pet trader llama should always be steerable");
		check(server -> PetMounts.bagRows(mob(server, ids[0])) == 1, "merchant bag should give one row of saddlebags");
		server(server -> {
			Mob llama = mob(server, ids[0]);
			grant(llama, "escort", 1);
			llama.hurtServer(server.overworld(), server.overworld().damageSources().mobAttack(mob(server, ids[2])), 1.0F);
			return null;
		});
		check(server -> mob(server, ids[1]).getTarget() == mob(server, ids[2]), "escort should call the zombie on the attacker");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- skeleton horse

	private void skeletonHorse() {
		UUID[] ids = server(server -> {
			Mob horse = pet(server, EntityTypes.SKELETON_HORSE, 0.0, 3.0);
			grant(horse, "skeleton_cavalry", 1, "hard_bones", 1);
			Pets.setOrder(horse, PetOrder.FOLLOW);
			Mob skeleton = pet(server, EntityTypes.SKELETON, 2.0, 3.0);
			Pets.setOrder(skeleton, PetOrder.FOLLOW);
			return new UUID[]{horse.getUUID(), skeleton.getUUID()};
		});
		check(server -> {
			Mob horse = mob(server, ids[0]);
			horse.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
			horse.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 0));
			return !horse.hasEffect(MobEffects.POISON) && !horse.hasEffect(MobEffects.WITHER);
		}, "hard bones should keep poison and wither off");
		context.waitTicks(25);
		check(server -> mob(server, ids[1]).getVehicle() == mob(server, ids[0]), "skeleton cavalry: the skeleton should get on the horse");
		server(server -> {
			useItem(server, mob(server, ids[0]), ItemStack.EMPTY);
			return null;
		});
		check(server -> !mob(server, ids[1]).isPassenger(), "the owner's empty hand should make the skeleton get off");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- zombie horse

	private void zombieHorse() {
		UUID id = server(server -> {
			Mob horse = pet(server, EntityTypes.ZOMBIE_HORSE, 0.0, 3.0);
			grant(horse, "tireless_stride", 1, "carrion_feast", 1);
			return horse.getUUID();
		});
		context.waitTicks(2);
		check(server -> mob(server, id).getAttributeValue(Attributes.MOVEMENT_EFFICIENCY) >= 1.0, "tireless stride should ignore slow blocks");
		String feast = server(server -> {
			Mob horse = mob(server, id);
			horse.setHealth(4.0F);
			useItem(server, horse, new ItemStack(Items.ROTTEN_FLESH));
			return horse.getHealth() >= 8.0F && horse.hasEffect(MobEffects.ABSORPTION) ? null : "health " + horse.getHealth();
		});
		if (feast != null) {
			throw new AssertionError("carrion feast should heal 4 and give absorption: " + feast);
		}
		cleanup(new UUID[]{id});
	}

	// ---------------------------------------------------------------- camel husk

	private void camelHusk() {
		UUID[] ids = server(server -> {
			Mob camel = pet(server, EntityTypes.CAMEL_HUSK, 0.0, 3.0);
			grant(camel, "armed_pillion", 1, "dry_hide", 1);
			Mob zombie = pet(server, EntityTypes.ZOMBIE, 2.0, 3.0);
			Pets.setOrder(zombie, PetOrder.FOLLOW);
			return new UUID[]{camel.getUUID(), zombie.getUUID()};
		});
		check(server -> {
			Mob camel = mob(server, ids[0]);
			return lost(server, camel, server.overworld().damageSources().cactus(), HIT) == 0.0F
					&& lost(server, camel, server.overworld().damageSources().inFire(), HIT) == 0.0F
					&& lost(server, camel, server.overworld().damageSources().generic(), HIT) > 0.0F;
		}, "dry hide should stop cactus and fire damage only");
		server(server -> player(server).startRiding(mob(server, ids[0]), true, false));
		context.waitTicks(25);
		check(server -> mob(server, ids[1]).getVehicle() == mob(server, ids[0]) && player(server).getVehicle() == mob(server, ids[0]),
				"armed pillion: the zombie should ride behind the owner");
		server(server -> {
			player(server).stopRiding();
			return null;
		});
		context.waitTicks(25);
		check(server -> !mob(server, ids[1]).isPassenger(), "the pillion rider should get off with the owner");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- strider

	private void strider() {
		UUID id = server(server -> {
			Mob strider = pet(server, EntityTypes.STRIDER, 0.0, 3.0);
			grant(strider, "lava_walker", 1, "heat_shield", 1, "thermal_skin", 1);
			strider.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
			((Strider) strider).setSuffocating(true);
			player(server).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			player(server).startRiding(strider, true, false);
			return strider.getUUID();
		});
		check(server -> !((Strider) mob(server, id)).isSuffocating(), "thermal skin: the strider should never be cold");
		check(server -> mob(server, id).getControllingPassenger() == player(server), "lava walker: the owner should steer without a fungus");
		context.waitTicks(25);
		check(server -> player(server).hasEffect(MobEffects.FIRE_RESISTANCE), "heat shield: the rider should not burn");
		server(server -> {
			player(server).stopRiding();
			player(server).removeEffect(MobEffects.FIRE_RESISTANCE);
			return null;
		});
		cleanup(new UUID[]{id});
	}

	// ---------------------------------------------------------------- nautilus

	private void nautilus() {
		UUID[] ids = server(server -> {
			Mob nautilus = pet(server, EntityTypes.NAUTILUS, 0.0, 3.0);
			grant(nautilus, "shell", 1, "bubbles", 1);
			Mob zombie = pet(server, EntityTypes.ZOMBIE, 2.0, 3.0);
			Mob drowned = victim(server, EntityTypes.DROWNED, 0.0, 8.0);
			return new UUID[]{nautilus.getUUID(), zombie.getUUID(), drowned.getUUID()};
		});
		String shell = server(server -> {
			Mob nautilus = mob(server, ids[0]);
			Mob drowned = mob(server, ids[2]);
			float hit = lost(server, nautilus, server.overworld().damageSources().mobAttack(drowned), HIT);
			ThrownTrident trident = new ThrownTrident(server.overworld(), drowned, new ItemStack(Items.TRIDENT));
			float tridentHit = lost(server, nautilus, server.overworld().damageSources().trident(trident, drowned), HIT);
			return near(hit, HIT * 0.8F) && tridentHit == 0.0F ? null : hit + " and trident " + tridentHit;
		});
		if (shell != null) {
			throw new AssertionError("shell should take 20% off and stop drowned tridents: " + shell);
		}
		server(server -> player(server).startRiding(mob(server, ids[0]), true, false));
		context.waitTicks(25);
		check(server -> mob(server, ids[1]).hasEffect(MobEffects.BREATH_OF_THE_NAUTILUS), "bubbles should share the breath with the zombie");
		server(server -> {
			player(server).stopRiding();
			return null;
		});
		cleanup(ids);
	}

	// ---------------------------------------------------------------- zombie nautilus

	private void zombieNautilus() {
		UUID[] ids = server(server -> {
			Mob nautilus = pet(server, EntityTypes.ZOMBIE_NAUTILUS, 0.0, 3.0);
			grant(nautilus, "drowned_rider", 1, "undead_body", 1);
			Pets.setOrder(nautilus, PetOrder.FOLLOW);
			Mob drowned = pet(server, EntityTypes.DROWNED, 2.0, 3.0);
			Pets.setOrder(drowned, PetOrder.FOLLOW);
			Mob prey = victim(server, EntityTypes.VINDICATOR, -3.0, 3.0);
			return new UUID[]{nautilus.getUUID(), drowned.getUUID(), prey.getUUID()};
		});
		check(server -> {
			Mob nautilus = mob(server, ids[0]);
			nautilus.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
			return !nautilus.hasEffect(MobEffects.POISON);
		}, "undead body should keep poison off");
		String kill = server(server -> {
			Mob nautilus = mob(server, ids[0]);
			nautilus.setHealth(4.0F);
			Mob prey = mob(server, ids[2]);
			prey.hurtServer(server.overworld(), server.overworld().damageSources().mobAttack(nautilus), 1000.0F);
			return !prey.isAlive() && nautilus.getHealth() >= 7.0F ? null : "health " + nautilus.getHealth();
		});
		if (kill != null) {
			throw new AssertionError("undead body should heal 4 on a kill: " + kill);
		}
		context.waitTicks(25);
		check(server -> mob(server, ids[1]).getVehicle() == mob(server, ids[0]), "drowned rider: the drowned should get on the nautilus");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- helpers

	/** Health {@code victim} loses to one hit, its hurt cooldown cleared first and its health restored after. */
	private static float lost(MinecraftServer server, LivingEntity victim, DamageSource source, float amount) {
		victim.damageCooldownTime = 0;
		victim.setHealth(victim.getMaxHealth());
		float before = victim.getHealth();
		victim.hurtServer(server.overworld(), source, amount);
		float lost = before - victim.getHealth();
		victim.setHealth(victim.getMaxHealth());
		victim.damageCooldownTime = 0;
		return lost;
	}

	private static boolean near(float actual, float expected) {
		return Math.abs(actual - expected) < EPSILON;
	}

	private static void useItem(MinecraftServer server, Mob mob, ItemStack stack) {
		ServerPlayer player = player(server);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		UseEntityCallback.EVENT.invoker().interact(player, server.overworld(), InteractionHand.MAIN_HAND, mob, null);
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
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

	private void cleanup(UUID[] ids) {
		server(server -> {
			for (UUID id : ids) {
				Entity entity = server.overworld().getEntity(id);
				if (entity != null) {
					entity.discard();
				}
			}
			player(server).removeAttached(PetAttachments.ROSTER);
			return null;
		});
		context.waitTicks(5);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static Mob mob(MinecraftServer server, UUID id) {
		Entity entity = server.overworld().getEntity(id);
		if (!(entity instanceof Mob mob)) {
			throw new AssertionError("Mob " + id + " is not loaded");
		}
		return mob;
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

	/** A wild enemy that stands still. */
	private static Mob victim(MinecraftServer server, EntityType<? extends Mob> type, double dx, double dz) {
		ServerPlayer player = player(server);
		Mob mob = type.create(player.level(), EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX() + dx, player.getY(), player.getZ() + dz, 0.0F, 0.0F);
		mob.setNoAi(true);
		player.level().addFreshEntity(mob);
		return mob;
	}

	/** Leaves the pet with this one skill. */
	private static void only(Mob pet, String node) {
		pet.setAttached(PetAttachments.PET, Pets.get(pet).withSkills(Map.of(node, 1)));
		PetSkills.apply(pet, false);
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
}
