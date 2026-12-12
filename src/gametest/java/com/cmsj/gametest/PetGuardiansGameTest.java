package com.cmsj.gametest;

import com.cmsj.item.CollarTier;
import com.cmsj.item.ModItems;
import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.combat.IronGolemKind;
import com.cmsj.pet.level.PetProfiles;
import com.cmsj.pet.roster.PetKeeper;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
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
import net.minecraft.world.entity.ai.goal.GolemRandomStrollInVillageGoal;
import net.minecraft.world.entity.ai.goal.MoveBackToVillageGoal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The third combat batch: iron golem, snow golem, cave spider and wither skeleton. */
public class PetGuardiansGameTest implements FabricClientGameTest {
	private static final List<EntityType<? extends Mob>> BATCH = List.of(EntityTypes.IRON_GOLEM, EntityTypes.SNOW_GOLEM, EntityTypes.CAVE_SPIDER,
			EntityTypes.WITHER_SKELETON);
	/** Ids of the trees under test: the trees load with the data packs, after this class. */
	private static final List<String> TREES = List.of("iron_golem", "snow_golem", "cave_spider", "wither_skeleton");
	private static final List<CollarTier> COLLARS = List.of(CollarTier.DIAMOND, CollarTier.IRON, CollarTier.IRON, CollarTier.NETHERITE);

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
			run("gamemode survival @a");
			context.waitTicks(20);
			context.getInput().lookAt(0.0F, 25.0F);

			batch();
			ironGolem();
			snowGolem();
			caveSpider();
			witherSkeleton();
			fixes();
		}
	}

	// ---------------------------------------------------------------- the batch

	private void batch() {
		List<UUID> ids = new ArrayList<>();
		for (int i = 0; i < BATCH.size(); i++) {
			EntityType<? extends Mob> type = BATCH.get(i);
			String treeId = TREES.get(i);
			SkillTree tree = SkillTrees.get(treeId);
			CollarTier collar = COLLARS.get(i);
			int index = i;
			check(server -> BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type).is(Pets.CAPTURABLE) && PetProfiles.get(type).collar() == collar,
					type + " should be capturable with the " + collar + " collar");
			UUID id = server(server -> pet(server, type, -4.5 + index * 3.0, 6.0).getUUID());
			ids.add(id);
			check(server -> {
				Mob pet = mob(server, id);
				return pet.isAlive() && PetCategory.of(pet) == PetCategory.COMBAT && PetSkills.tree(pet).id().equals(treeId)
						&& tree.nodes().stream().filter(node -> node.tier() == 3).count() == 3;
			}, type + " should be a combat pet with its own tree");
		}
		context.waitTicks(40);
		context.takeScreenshot("guardians_pets");
		check(server -> ((MobAccessor) mob(server, ids.getFirst())).cmsj$getGoalSelector().getAvailableGoals().stream()
				.noneMatch(goal -> goal.getGoal() instanceof MoveBackToVillageGoal || goal.getGoal() instanceof GolemRandomStrollInVillageGoal),
				"a pet iron golem should not walk back to its village");
		cleanup(ids.toArray(UUID[]::new));
	}

	// ---------------------------------------------------------------- iron golem

	private void ironGolem() {
		UUID[] ids = server(server -> {
			Mob golem = pet(server, EntityTypes.IRON_GOLEM, 0.0, 3.0);
			grant(golem, "seismic_slam", 1, "taunt", 1, "iron_skin", 1);
			Mob target = victim(server, EntityTypes.VINDICATOR, 0.0, 6.0);
			Mob neighbour = victim(server, EntityTypes.VINDICATOR, 1.5, 6.5);
			return new UUID[]{golem.getUUID(), target.getUUID(), neighbour.getUUID()};
		});
		check(server -> {
			Mob golem = mob(server, ids[0]);
			mob(server, ids[1]).hurtServer(level(server), level(server).damageSources().mobAttack(golem), 6.0F);
			Mob neighbour = mob(server, ids[2]);
			return neighbour.getHealth() < neighbour.getMaxHealth() && neighbour.getDeltaMovement().y > 0.2;
		}, "seismic slam should hurt and launch the enemies around the target");
		check(server -> {
			Mob attacker = mob(server, ids[2]);
			attacker.setTarget(player(server));
			return IronGolemKind.taunt(level(server), mob(server, ids[0])) > 0 && attacker.getTarget() == mob(server, ids[0]);
		}, "taunt should turn monsters from the owner to the golem");
		check(server -> {
			Mob golem = mob(server, ids[0]);
			golem.setHealth(golem.getMaxHealth() * 0.2F);
			golem.hurtServer(level(server), level(server).damageSources().mobAttack(mob(server, ids[1])), 1.0F);
			MobEffectInstance resistance = golem.getEffect(MobEffects.RESISTANCE);
			return resistance != null && resistance.getAmplifier() == 1 && golem.hasEffect(MobEffects.ABSORPTION);
		}, "iron skin should harden the golem at low health");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- snow golem

	private void snowGolem() {
		UUID[] ids = server(server -> {
			Mob golem = pet(server, EntityTypes.SNOW_GOLEM, 0.0, 2.0);
			Pets.setOrder(golem, PetOrder.FOLLOW);
			grant(golem, "blizzard", 1, "deep_freeze", 1, "cold_heart", 1);
			Mob target = victim(server, EntityTypes.VINDICATOR, 0.0, 7.0);
			golem.setTarget(target);
			Mob plain = pet(server, EntityTypes.SNOW_GOLEM, 3.0, 2.0);
			return new UUID[]{golem.getUUID(), target.getUUID(), plain.getUUID()};
		});
		context.waitTicks(4);
		// Snowballs fly 1.6 blocks a tick and hit the target within a few ticks, so look at the cooldown, not the sky.
		check(server -> !PetCooldowns.ready(mob(server, ids[0]), PetStat.BLIZZARD), "blizzard should have been thrown");
		context.takeScreenshot("guardians_blizzard");
		context.waitTicks(40);
		check(server -> {
			Mob target = mob(server, ids[1]);
			MobEffectInstance slowness = target.getEffect(MobEffects.SLOWNESS);
			return target.getHealth() < target.getMaxHealth() && slowness != null && slowness.getAmplifier() == 1;
		}, "pet snowballs should hurt and deep freeze should slow");
		check(server -> {
			var fire = level(server).damageSources().onFire();
			return !ServerLivingEntityEvents.ALLOW_DAMAGE.invoker().allowDamage(mob(server, ids[0]), fire, 1.0F)
					&& ServerLivingEntityEvents.ALLOW_DAMAGE.invoker().allowDamage(mob(server, ids[2]), fire, 1.0F);
		}, "cold heart should stop the melting");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- cave spider

	private void caveSpider() {
		UUID[] ids = server(server -> {
			Mob spider = pet(server, EntityTypes.CAVE_SPIDER, 0.0, 3.0);
			grant(spider, "neurotoxin", 1, "brood", 1, "antivenom", 1);
			Mob target = victim(server, EntityTypes.VINDICATOR, 0.0, 6.0);
			return new UUID[]{spider.getUUID(), target.getUUID()};
		});
		check(server -> {
			Mob target = mob(server, ids[1]);
			target.hurtServer(level(server), level(server).damageSources().mobAttack(mob(server, ids[0])), 1.0F);
			MobEffectInstance poison = target.getEffect(MobEffects.POISON);
			return poison != null && poison.getAmplifier() == 1 && target.hasEffect(MobEffects.NAUSEA);
		}, "neurotoxin should poison (II) and nauseate, even on easy");
		server(server -> {
			mob(server, ids[0]).setTarget(mob(server, ids[1]));
			player(server).addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
			return null;
		});
		context.waitTicks(15);
		check(server -> level(server).getEntitiesOfClass(Mob.class, player(server).getBoundingBox().inflate(16.0),
				mob -> mob.getType() == EntityTypes.CAVE_SPIDER && PetMinions.isMinion(mob) && Pets.sameTeam(mob, player(server))).size() == 2,
				"brood should call two cave spiders");
		check(server -> !player(server).hasEffect(MobEffects.POISON), "antivenom should cure the owner's poison");
		context.takeScreenshot("guardians_brood");
		server(server -> {
			for (Mob minion : level(server).getEntitiesOfClass(Mob.class, player(server).getBoundingBox().inflate(16.0), PetMinions::isMinion)) {
				minion.discard();
			}
			return null;
		});
		cleanup(ids);
	}

	// ---------------------------------------------------------------- wither skeleton

	private void witherSkeleton() {
		UUID[] ids = server(server -> {
			Mob skeleton = pet(server, EntityTypes.WITHER_SKELETON, 0.0, 3.0);
			grant(skeleton, "decay", 1, "skull_collector", 1, "soul_shield", 1);
			Mob target = victim(server, EntityTypes.VINDICATOR, 0.0, 6.0);
			return new UUID[]{skeleton.getUUID(), target.getUUID()};
		});
		for (int i = 0; i < 3; i++) {
			server(server -> {
				mob(server, ids[1]).hurtServer(level(server), level(server).damageSources().mobAttack(mob(server, ids[0])), 1.0F);
				return null;
			});
			context.waitTicks(12);
		}
		check(server -> {
			MobEffectInstance wither = mob(server, ids[1]).getEffect(MobEffects.WITHER);
			return wither != null && wither.getAmplifier() == 2;
		}, "decay should stack Wither up to III");

		int heads = server(server -> {
			Mob skeleton = mob(server, ids[0]);
			int count = 0;
			for (int i = 0; i < 40; i++) {
				Mob creeper = victim(server, EntityTypes.CREEPER, 0.0, 10.0);
				creeper.hurtServer(level(server), level(server).damageSources().mobAttack(skeleton), 1000.0F);
			}
			for (ItemEntity item : level(server).getEntitiesOfClass(ItemEntity.class, player(server).getBoundingBox().inflate(16.0))) {
				if (item.getItem().is(Items.CREEPER_HEAD)) {
					count += item.getItem().getCount();
				}
				item.discard();
			}
			return count;
		});
		if (heads < 1 || heads > 20) {
			throw new AssertionError("skull collector should drop some heads (15%), got " + heads + " of 40");
		}

		server(server -> {
			ServerPlayer player = player(server);
			player.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, 0));
			player.igniteForTicks(100);
			return null;
		});
		context.waitTicks(15);
		check(server -> {
			ServerPlayer player = player(server);
			boolean shielded = !player.hasEffect(MobEffects.WITHER) && player.hasEffect(MobEffects.FIRE_RESISTANCE);
			player.clearFire();
			player.removeAllEffects();
			player.setHealth(player.getMaxHealth());
			return shielded;
		}, "soul shield should clear Wither and give Fire Resistance while burning");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- game fixes

	private void fixes() {
		// The pets of the tests above are gone but still on the roster; with 6 of them a new capture would go to storage.
		server(server -> {
			player(server).removeAttached(PetAttachments.ROSTER);
			return null;
		});
		// A village's golem refuses the collar; one built by a player accepts it.
		UUID golem = server(server -> {
			Mob mob = victim(server, EntityTypes.IRON_GOLEM, 0.0, 5.0);
			useCollar(server, mob);
			return mob.getUUID();
		});
		check(server -> !Pets.isPet(mob(server, golem)), "a village iron golem should refuse the collar");
		check(server -> {
			IronGolem mob = (IronGolem) mob(server, golem);
			mob.setPlayerCreated(true);
			useCollar(server, mob);
			return Pets.isPet(mob);
		}, "a player-built iron golem should accept the collar");

		// Tiny mobs get the health floor; bigger ones keep half their vanilla health.
		UUID[] small = server(server -> new UUID[]{pet(server, EntityTypes.SNOW_GOLEM, 3.0, 3.0).getUUID(),
				pet(server, EntityTypes.CHICKEN, -3.0, 3.0).getUUID(), pet(server, EntityTypes.ZOMBIE, -1.5, 3.0).getUUID()});
		check(server -> mob(server, small[0]).getMaxHealth() == 6.0F && mob(server, small[1]).getMaxHealth() == 6.0F
				&& mob(server, small[2]).getMaxHealth() == 10.0F, "small pets should have at least 6 health (3 hearts)");
		cleanup(small);

		// A cooldown is saved with the pet: storing and summoning it doesn't bring the ability back early.
		server(server -> {
			Mob mob = mob(server, golem);
			grant(mob, "iron_skin", 1);
			mob.setHealth(mob.getMaxHealth() * 0.2F);
			mob.hurtServer(level(server), level(server).damageSources().generic(), 1.0F);
			return null;
		});
		check(server -> !PetCooldowns.ready(mob(server, golem), PetStat.IRON_SKIN), "iron skin should be cooling down");
		server(server -> {
			PetKeeper.store(player(server), golem);
			return null;
		});
		context.waitTicks(10);
		check(server -> server.overworld().getEntity(golem) == null, "the golem should be stored");
		server(server -> {
			PetKeeper.summon(player(server), golem);
			return null;
		});
		context.waitTicks(10);
		check(server -> {
			Mob mob = mob(server, golem);
			return !PetCooldowns.ready(mob, PetStat.IRON_SKIN) && PetCooldowns.ticksLeft(mob, PetStat.IRON_SKIN) > 0L;
		}, "the cooldown should survive storing and summoning the pet");
		cleanup(new UUID[]{golem});
	}

	private static void useCollar(MinecraftServer server, Mob mob) {
		ServerPlayer player = player(server);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DIAMOND_COLLAR, 4));
		UseEntityCallback.EVENT.invoker().interact(player, level(server),
				InteractionHand.MAIN_HAND, mob, null);
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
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
