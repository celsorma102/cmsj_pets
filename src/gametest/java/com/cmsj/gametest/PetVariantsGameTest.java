package com.cmsj.gametest;

import com.cmsj.item.CollarTier;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.level.PetProfiles;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.skeleton.Bogged;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The first batch of variants: husk, drowned, zombie villager, stray, bogged, parched and magma cube. */
public class PetVariantsGameTest implements FabricClientGameTest {
	private static final List<EntityType<? extends Mob>> BATCH = List.of(EntityTypes.HUSK, EntityTypes.DROWNED, EntityTypes.ZOMBIE_VILLAGER,
			EntityTypes.STRAY, EntityTypes.BOGGED, EntityTypes.PARCHED, EntityTypes.MAGMA_CUBE);
	/** Ids of the trees under test: the trees load with the data packs, after this class. */
	private static final List<String> TREES = List.of("husk", "drowned", "zombie_villager", "stray", "bogged", "parched", "magma_cube");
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
			noConversion();
			husk();
			drowned();
			zombieVillager();
			stray();
			bogged();
			parched();
			magmaCube();
		}
	}

	// ---------------------------------------------------------------- the batch

	private void batch() {
		for (int i = 0; i < BATCH.size(); i++) {
			EntityType<? extends Mob> type = BATCH.get(i);
			String treeId = TREES.get(i);
			SkillTree tree = SkillTrees.get(treeId);
			check(server -> BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type).is(Pets.CAPTURABLE) && PetProfiles.get(type).collar() == CollarTier.IRON,
					type + " should be capturable with the iron collar");
			UUID id = server(server -> pet(server, type, 0.0, 3.0).getUUID());
			boolean equipment = type != EntityTypes.MAGMA_CUBE;
			check(server -> {
				Mob pet = mob(server, id);
				return pet.isAlive() && PetCategory.of(pet) == PetCategory.COMBAT && PetSkills.tree(pet).id().equals(treeId)
						&& tree.nodes().stream().filter(node -> node.tier() == 3).count() == 3 && Pets.hasEquipment(pet) == equipment;
			}, type + " should be a combat pet with its own tree" + (equipment ? " and equipment slots" : ""));
			cleanup(new UUID[]{id});
		}
	}

	/** A pet skeleton freezing in powder snow stays the owner's skeleton instead of turning into a wild stray. */
	private void noConversion() {
		UUID id = server(server -> {
			Mob skeleton = pet(server, EntityTypes.SKELETON, 0.0, 3.0);
			((Skeleton) skeleton).startFreezeConversion(1);
			return skeleton.getUUID();
		});
		context.waitTicks(10);
		check(server -> server.overworld().getEntity(id) instanceof Skeleton skeleton && skeleton.isAlive() && Pets.isPet(skeleton),
				"a pet skeleton should never turn into a stray");
		cleanup(new UUID[]{id});
	}

	// ---------------------------------------------------------------- husk

	private void husk() {
		UUID[] ids = server(server -> {
			Mob husk = pet(server, EntityTypes.HUSK, 0.0, 3.0);
			grant(husk, "famished_sands", 1, "dust_storm", 1, "mummified", 1);
			Mob plain = pet(server, EntityTypes.HUSK, 3.0, 3.0);
			Mob target = victim(server, EntityTypes.VINDICATOR, 0.0, 5.0);
			return new UUID[]{husk.getUUID(), plain.getUUID(), target.getUUID()};
		});
		String famished = server(server -> {
			Mob husk = mob(server, ids[0]);
			LivingEntity target = mob(server, ids[2]);
			float fed = lost(server, target, server.overworld().damageSources().mobAttack(husk), HIT);
			MobEffectInstance hunger = target.getEffect(MobEffects.HUNGER);
			float hungry = lost(server, target, server.overworld().damageSources().mobAttack(husk), HIT);
			return hunger != null && hunger.getAmplifier() == 1 && near(hungry, fed * 1.3F) ? null : "hunger " + hunger + ", " + fed + " then " + hungry;
		});
		if (famished != null) {
			throw new AssertionError("famished sands should give Hunger II and hit hungry targets 30% harder: " + famished);
		}
		server(server -> {
			mob(server, ids[0]).setTarget(mob(server, ids[2]));
			return null;
		});
		context.waitTicks(5);
		check(server -> mob(server, ids[2]).hasEffect(MobEffects.BLINDNESS), "dust storm should blind the enemies around");
		check(server -> {
			DamageSource fire = server.overworld().damageSources().inFire();
			return near(lost(server, mob(server, ids[0]), fire, HIT), lost(server, mob(server, ids[1]), fire, HIT) * 0.6F);
		}, "mummified should take 40% less fire damage");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- drowned

	private void drowned() {
		UUID[] ids = server(server -> {
			Mob drowned = pet(server, EntityTypes.DROWNED, 0.0, 3.0);
			grant(drowned, "storm_trident", 1, "undertow", 1, "drowned_breath", 1);
			Mob plain = pet(server, EntityTypes.DROWNED, 3.0, 3.0);
			Mob target = victim(server, EntityTypes.VINDICATOR, 0.0, 6.0);
			return new UUID[]{drowned.getUUID(), plain.getUUID(), target.getUUID()};
		});
		check(server -> {
			LivingEntity target = mob(server, ids[2]);
			return near(lost(server, target, trident(server, mob(server, ids[0])), HIT), lost(server, target, trident(server, mob(server, ids[1])), HIT) + 2.0F);
		}, "storm trident should add 2 damage to thrown tridents");
		run("weather thunder");
		// Rain and thunder build up a little each tick before the level counts as thundering.
		for (int tick = 0; tick < 200 && !server(server -> server.overworld().isThundering()); tick += 10) {
			context.waitTicks(10);
		}
		check(server -> {
			LivingEntity target = mob(server, ids[2]);
			target.setHealth(target.getMaxHealth());
			target.damageCooldownTime = 0;
			target.hurtServer(server.overworld(), trident(server, mob(server, ids[0])), HIT);
			return !server.overworld().getEntitiesOfClass(LightningBolt.class, target.getBoundingBox().inflate(4.0)).isEmpty();
		}, "storm trident should call lightning in a thunderstorm");
		run("weather clear");
		cleanup(ids);

		// In a pool: undertow pulls and slows a swimmer, drowned breath heals and speeds the drowned up.
		pool(Blocks.WATER.defaultBlockState());
		UUID[] wet = server(server -> {
			Mob drowned = pet(server, EntityTypes.DROWNED, 0.0, 10.0);
			grant(drowned, "undertow", 1, "drowned_breath", 1);
			Pets.setHunger(drowned, 10.0F);
			drowned.setHealth(drowned.getMaxHealth() - 4.0F);
			Mob target = victim(server, EntityTypes.VINDICATOR, 0.0, 15.0);
			drowned.setTarget(target);
			return new UUID[]{drowned.getUUID(), target.getUUID()};
		});
		context.waitTicks(10);
		check(server -> {
			MobEffectInstance slowness = mob(server, wet[1]).getEffect(MobEffects.SLOWNESS);
			return slowness != null && slowness.getAmplifier() == 1;
		}, "undertow should slow an enemy in the water");
		check(server -> {
			Mob drowned = mob(server, wet[0]);
			return drowned.getAttributeValue(Attributes.MOVEMENT_SPEED) > drowned.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) * 1.25;
		}, "drowned breath should make it swim faster");
		context.waitTicks(45);
		check(server -> mob(server, wet[0]).getHealth() > mob(server, wet[0]).getMaxHealth() - 4.0F, "drowned breath should heal in water");
		cleanup(wet);
		pool(Blocks.AIR.defaultBlockState());
	}

	// ---------------------------------------------------------------- zombie villager

	private void zombieVillager() {
		UUID[] ids = server(server -> {
			Mob villager = pet(server, EntityTypes.ZOMBIE_VILLAGER, 0.0, 3.0);
			grant(villager, "villager_fury", 1, "trade", 1, "almost_cured", 1);
			ZombieVillager zombie = (ZombieVillager) villager;
			zombie.setVillagerData(zombie.getVillagerData().withProfession(server.registryAccess(), VillagerProfession.ARMORER));
			Mob plain = pet(server, EntityTypes.ZOMBIE_VILLAGER, 3.0, 3.0);
			Mob target = victim(server, EntityTypes.VINDICATOR, 0.0, 6.0);
			return new UUID[]{villager.getUUID(), plain.getUUID(), target.getUUID()};
		});
		check(server -> {
			LivingEntity target = mob(server, ids[2]);
			DamageSource fury = server.overworld().damageSources().mobAttack(mob(server, ids[0]));
			return near(lost(server, target, fury, HIT), lost(server, target, server.overworld().damageSources().mobAttack(mob(server, ids[1])), HIT) * 1.15F);
		}, "villager fury should hit 15% harder with the owner close");
		context.waitTicks(2);
		check(server -> mob(server, ids[0]).getAttributeValue(Attributes.ARMOR) >= mob(server, ids[1]).getAttributeValue(Attributes.ARMOR) + 4.0,
				"an armorer with trade should wear 4 more armor");
		check(server -> {
			Mob villager = mob(server, ids[0]);
			villager.setHealth(2.0F);
			useItem(server, villager, new ItemStack(Items.GOLDEN_APPLE));
			MobEffectInstance absorption = villager.getEffect(MobEffects.ABSORPTION);
			return villager.getHealth() == villager.getMaxHealth() && absorption != null && absorption.getAmplifier() == 1;
		}, "almost cured: a golden apple should heal fully and give Absorption II");
		check(server -> {
			ZombieVillager plain = (ZombieVillager) mob(server, ids[1]);
			plain.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600, 0));
			ItemStack apple = new ItemStack(Items.GOLDEN_APPLE);
			useItem(server, plain, apple);
			return !plain.isConverting() && apple.getCount() == 1;
		}, "a fed pet zombie villager should refuse the golden apple instead of starting a cure");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- stray

	private void stray() {
		UUID[] ids = server(server -> {
			Mob stray = pet(server, EntityTypes.STRAY, 0.0, 3.0);
			grant(stray, "piercing_ice", 1, "frost_arrow", 1, "eternal_cold", 1);
			Mob target = victim(server, EntityTypes.VINDICATOR, 0.0, 6.0);
			return new UUID[]{stray.getUUID(), target.getUUID()};
		});
		check(server -> {
			LivingEntity target = mob(server, ids[1]);
			boolean frozenEarly = false;
			for (int i = 0; i < 2; i++) {
				lost(server, target, arrow(server, mob(server, ids[0])), 1.0F);
				frozenEarly |= frozen(target);
			}
			lost(server, target, arrow(server, mob(server, ids[0])), 1.0F);
			return !frozenEarly && frozen(target);
		}, "frost arrow should freeze the target on the third arrow");
		check(server -> {
			LivingEntity target = mob(server, ids[1]);
			target.removeAllEffects();
			float plain = lost(server, target, arrow(server, mob(server, ids[0])), HIT);
			target.removeAllEffects();
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 200, 0));
			float slowed = lost(server, target, arrow(server, mob(server, ids[0])), HIT);
			return near(slowed, plain * 1.25F);
		}, "piercing ice should add 25% arrow damage against slowed targets");
		check(server -> {
			Mob stray = mob(server, ids[0]);
			stray.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 200, 0));
			return !stray.hasEffect(MobEffects.SLOWNESS) && lost(server, stray, server.overworld().damageSources().freeze(), HIT) == 0.0F;
		}, "eternal cold should resist Slowness and freezing");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- bogged

	private void bogged() {
		UUID[] ids = server(server -> {
			Mob bogged = pet(server, EntityTypes.BOGGED, 0.0, 3.0);
			grant(bogged, "spores", 1, "harvest", 1, "swamp", 1);
			Mob target = victim(server, EntityTypes.VINDICATOR, 0.0, 6.0);
			return new UUID[]{bogged.getUUID(), target.getUUID()};
		});
		check(server -> {
			LivingEntity target = mob(server, ids[1]);
			target.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0), mob(server, ids[0]));
			MobEffectInstance poison = target.getEffect(MobEffects.POISON);
			return poison != null && poison.getAmplifier() == 1 && poison.getDuration() > 150;
		}, "spores should turn the bogged's Poison into Poison II for twice as long");
		check(server -> {
			Mob bogged = mob(server, ids[0]);
			bogged.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
			return !bogged.hasEffect(MobEffects.POISON);
		}, "swamp should resist Poison");
		server(server -> {
			((Bogged) mob(server, ids[0])).shear(server.overworld(), SoundSource.PLAYERS, new ItemStack(Items.SHEARS));
			return null;
		});
		context.waitTicks(25);
		check(server -> ((Bogged) mob(server, ids[0])).isSheared(), "the sheared bogged should wait before its mushrooms grow back");
		server(server -> {
			// The regrowth time has passed.
			PetCooldowns.reset(mob(server, ids[0]));
			return null;
		});
		context.waitTicks(25);
		check(server -> !((Bogged) mob(server, ids[0])).isSheared(), "harvest should grow the mushrooms back");
		cleanup(ids);

		pool(Blocks.WATER.defaultBlockState());
		UUID wet = server(server -> {
			Mob bogged = pet(server, EntityTypes.BOGGED, 0.0, 10.0);
			grant(bogged, "swamp", 1);
			Pets.setHunger(bogged, 10.0F);
			bogged.setHealth(bogged.getMaxHealth() - 4.0F);
			return bogged.getUUID();
		});
		context.waitTicks(45);
		check(server -> mob(server, wet).getHealth() > mob(server, wet).getMaxHealth() - 4.0F, "swamp should heal in water");
		cleanup(new UUID[]{wet});
		pool(Blocks.AIR.defaultBlockState());
	}

	// ---------------------------------------------------------------- parched

	private void parched() {
		UUID[] ids = server(server -> {
			Mob parched = pet(server, EntityTypes.PARCHED, 0.0, 3.0);
			grant(parched, "thirst", 1, "mirage", 1, "desert_rider", 1);
			Mob plain = pet(server, EntityTypes.PARCHED, 3.0, 3.0);
			Mob target = victim(server, EntityTypes.ZOMBIE, 0.0, 6.0);
			Mob camel = pet(server, EntityTypes.CAMEL, -3.0, 3.0);
			return new UUID[]{parched.getUUID(), plain.getUUID(), target.getUUID(), camel.getUUID()};
		});
		double armor = server(server -> mob(server, ids[2]).getAttributeValue(Attributes.ARMOR));
		check(server -> {
			LivingEntity target = mob(server, ids[2]);
			target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600, 0));
			lost(server, target, server.overworld().damageSources().mobAttack(mob(server, ids[0])), 1.0F);
			return target.getAttributeValue(Attributes.ARMOR) < armor * 0.85;
		}, "thirst should take armor from a weakened target");
		context.waitTicks(110);
		check(server -> mob(server, ids[2]).getAttributeValue(Attributes.ARMOR) == armor, "the armor should come back after 5 s");
		check(server -> {
			Mob parched = mob(server, ids[0]);
			lost(server, parched, server.overworld().damageSources().generic(), 1.0F);
			return parched.hasEffect(MobEffects.INVISIBILITY);
		}, "mirage should turn the parched invisible when hit");
		check(server -> {
			Mob parched = mob(server, ids[0]);
			Mob camel = mob(server, ids[3]);
			DamageSource hit = server.overworld().damageSources().generic();
			float camelAlone = lost(server, camel, hit, HIT);
			if (!parched.startRiding(camel, true, false)) {
				throw new AssertionError("the parched should ride the camel");
			}
			boolean guarded = near(lost(server, parched, hit, HIT), lost(server, mob(server, ids[1]), hit, HIT) * 0.75F)
					&& near(lost(server, camel, hit, HIT), camelAlone * 0.75F);
			parched.stopRiding();
			return guarded;
		}, "desert rider should spare the parched and its mount a quarter of the damage");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- magma cube

	private void magmaCube() {
		UUID[] ids = server(server -> {
			Mob cube = pet(server, EntityTypes.MAGMA_CUBE, 0.0, 3.0);
			grant(cube, "molten_landing", 1, "embers", 1, "lava_core", 1);
			Mob toucher = victim(server, EntityTypes.ZOMBIE, 0.0, 3.0);
			Mob hitter = victim(server, EntityTypes.ZOMBIE, 4.0, 6.0);
			return new UUID[]{cube.getUUID(), toucher.getUUID(), hitter.getUUID()};
		});
		context.waitTicks(10);
		check(server -> mob(server, ids[1]).isOnFire(), "embers should set an enemy touching the cube on fire");
		check(server -> {
			Mob hitter = mob(server, ids[2]);
			lost(server, mob(server, ids[0]), server.overworld().damageSources().mobAttack(hitter), 1.0F);
			return hitter.isOnFire();
		}, "embers should set an enemy that hits the cube on fire");
		cleanup(new UUID[]{ids[1], ids[2]});

		UUID[] landing = server(server -> {
			Mob cube = mob(server, ids[0]);
			cube.setHealth(cube.getMaxHealth());
			// Only the landing skill now: the fire can't come from Embers.
			only(cube, "molten_landing");
			cube.setDeltaMovement(Vec3.ZERO);
			// Right beside where the cube comes down, not touching it.
			Mob target = victim(server, EntityTypes.VINDICATOR, cube.getX() - player(server).getX() + 1.5, cube.getZ() - player(server).getZ());
			cube.setTarget(target);
			cube.snapTo(cube.getX(), cube.getY() + 2.0, cube.getZ());
			return new UUID[]{target.getUUID()};
		});
		context.waitTicks(20);
		String landed = server(server -> {
			Mob target = mob(server, landing[0]);
			Mob cube = mob(server, ids[0]);
			return target.getHealth() < target.getMaxHealth() && target.isOnFire() ? null
					: "target " + target.getHealth() + "/" + target.getMaxHealth() + " fire " + target.isOnFire() + ", cube at " + cube.position()
					+ " ground " + cube.onGround() + " target " + cube.getTarget() + " size " + cube.getBbWidth() + " dist " + cube.distanceTo(target);
		});
		if (landed != null) {
			throw new AssertionError("molten landing should hurt and burn enemies near where the cube lands: " + landed);
		}
		cleanup(landing);

		server(server -> {
			BlockPos pos = player(server).blockPosition().offset(0, 0, 12);
			server.overworld().setBlockAndUpdate(pos, Blocks.LAVA.defaultBlockState());
			Mob cube = mob(server, ids[0]);
			only(cube, "lava_core");
			cube.setTarget(null);
			Pets.setHunger(cube, 10.0F);
			cube.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
			cube.setHealth(cube.getMaxHealth() - 4.0F);
			return null;
		});
		context.waitTicks(25);
		check(server -> mob(server, ids[0]).getHealth() > mob(server, ids[0]).getMaxHealth() - 4.0F, "lava core should heal in lava");
		cleanup(ids);
		server(server -> {
			server.overworld().setBlockAndUpdate(player(server).blockPosition().offset(0, 0, 12), Blocks.AIR.defaultBlockState());
			return null;
		});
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

	private static boolean frozen(LivingEntity target) {
		MobEffectInstance slowness = target.getEffect(MobEffects.SLOWNESS);
		return slowness != null && slowness.getAmplifier() >= 6;
	}

	private static DamageSource trident(MinecraftServer server, Mob thrower) {
		ThrownTrident trident = new ThrownTrident(server.overworld(), thrower, new ItemStack(Items.TRIDENT));
		return server.overworld().damageSources().trident(trident, thrower);
	}

	private static DamageSource arrow(MinecraftServer server, Mob shooter) {
		AbstractArrow arrow = ProjectileUtil.getMobArrow(shooter, new ItemStack(Items.ARROW), 1.0F, new ItemStack(Items.BOW));
		return server.overworld().damageSources().arrow(arrow, shooter);
	}

	/** Fills (or clears) a 7x9 pool two blocks deep, 8 to 16 blocks in front of the player. */
	private void pool(BlockState state) {
		server(server -> {
			BlockPos origin = player(server).blockPosition();
			for (int x = -3; x <= 3; x++) {
				for (int z = 8; z <= 16; z++) {
					for (int y = 0; y <= 1; y++) {
						server.overworld().setBlockAndUpdate(origin.offset(x, y, z), state);
					}
				}
			}
			return null;
		});
		context.waitTicks(5);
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
