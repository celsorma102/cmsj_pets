package com.cmsj.gametest;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKindEvents;
import com.cmsj.pet.kind.combat.EvokerKind;
import com.cmsj.pet.kind.combat.SlimeSplit;
import com.cmsj.pet.level.PetLevels;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.illager.Evoker;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The second combat batch: polar bear, enderman, slime and evoker, their vanilla fixes and their uniques. */
public class PetFightersGameTest implements FabricClientGameTest {
	private static final List<EntityType<? extends Mob>> BATCH = List.of(EntityTypes.POLAR_BEAR, EntityTypes.ENDERMAN, EntityTypes.SLIME,
			EntityTypes.EVOKER);
	/** Ids of the trees under test: the trees load with the data packs, after this class. */
	private static final List<String> TREES = List.of("polar_bear", "enderman", "slime", "evoker");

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

			batch();
			polarBear();
			enderman();
			slime();
			slimeFollows();
			slimeSplits();
			evoker();
		}
	}

	// ---------------------------------------------------------------- the batch

	private void batch() {
		Map<EntityType<?>, UUID> pets = new HashMap<>();
		for (int i = 0; i < BATCH.size(); i++) {
			EntityType<? extends Mob> type = BATCH.get(i);
			int index = i;
			check(server -> BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type).is(Pets.CAPTURABLE), type + " should be capturable");
			pets.put(type, server(server -> {
				Mob pet = pet(server, type, -3.0 + index * 2.0, 5.0);
				PetLevels.setLevel(pet, 5 + index * 8);
				return pet.getUUID();
			}));
		}
		context.waitTicks(40);
		context.takeScreenshot("fighters_pets");
		for (int i = 0; i < BATCH.size(); i++) {
			EntityType<? extends Mob> type = BATCH.get(i);
			String treeId = TREES.get(i);
			SkillTree tree = SkillTrees.get(treeId);
			UUID id = pets.get(type);
			check(server -> {
				Mob pet = mob(server, id);
				return pet.isAlive() && Pets.isPet(pet) && PetSkills.tree(pet).id().equals(treeId) && pet.getTarget() != player(server);
			}, type + " should be a living pet with its own tree that leaves the owner alone");
			check(server -> tree.nodes().stream().filter(node -> node.tier() == 3).count() == 3, tree.id() + " should have 3 unique nodes");
		}
		check(server -> ((MobAccessor) mob(server, pets.get(EntityTypes.EVOKER))).cmsj$getGoalSelector().getAvailableGoals().stream()
				.noneMatch(goal -> goal.getGoal() instanceof AvoidEntityGoal<?>), "a pet evoker should not run from its owner");
		check(server -> !((Evoker) mob(server, pets.get(EntityTypes.EVOKER))).canJoinRaid(), "a pet evoker should not join raids");
		check(server -> ((MobAccessor) mob(server, pets.get(EntityTypes.ENDERMAN))).cmsj$getGoalSelector().getAvailableGoals().stream()
				.noneMatch(goal -> goal.getGoal().getClass().getSimpleName().contains("Block")), "a pet enderman should not take blocks");
		cleanup(pets.values().toArray(UUID[]::new));
	}

	// ---------------------------------------------------------------- polar bear

	private void polarBear() {
		UUID[] ids = server(server -> {
			Mob bear = pet(server, EntityTypes.POLAR_BEAR, 0.0, 3.0);
			grant(bear, "maul", 1, "frost_walk", 1, "protective_instinct", 1);
			return new UUID[]{bear.getUUID(), victim(server, EntityTypes.VINDICATOR, 0.0, 5.0).getUUID(),
					victim(server, EntityTypes.VINDICATOR, 1.2, 5.5).getUUID()};
		});
		context.waitTicks(2);
		// Maul: the blow also hits the enemy next to the target.
		check(server -> {
			Mob bear = mob(server, ids[0]);
			LivingEntity other = (LivingEntity) mob(server, ids[2]);
			bear.doHurtTarget(level(server), (LivingEntity) mob(server, ids[1]));
			return other.getHealth() < other.getMaxHealth();
		}, "maul should hurt the enemies around the target");

		// Frost walk: water next to the owner freezes.
		BlockPos[] water = server(server -> {
			BlockPos below = player(server).blockPosition().below();
			return new BlockPos[]{below.offset(2, 0, 0), below.offset(2, 0, 1), below.offset(-2, 0, 0)};
		});
		Map<BlockPos, BlockState> before = server(server -> {
			Map<BlockPos, BlockState> states = new HashMap<>();
			for (BlockPos pos : water) {
				states.put(pos, level(server).getBlockState(pos));
				level(server).setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
				level(server).setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
			}
			return states;
		});
		context.waitTicks(6);
		check(server -> {
			for (BlockPos pos : water) {
				if (!level(server).getBlockState(pos).is(Blocks.FROSTED_ICE)) {
					return false;
				}
			}
			return true;
		}, "frost walk should freeze the water next to the owner");
		context.takeScreenshot("fighters_frost_walk");
		server(server -> {
			before.forEach((pos, state) -> level(server).setBlockAndUpdate(pos, state));
			return null;
		});

		// Protective instinct: the owner is hurt, the bear gets angry.
		check(server -> {
			Mob bear = mob(server, ids[0]);
			LivingEntity attacker = (LivingEntity) mob(server, ids[1]);
			ServerPlayer player = player(server);
			player.hurtServer(level(server), level(server).damageSources().mobAttack(attacker), 1.0F);
			player.setHealth(player.getMaxHealth());
			return bear.hasEffect(MobEffects.STRENGTH) && bear.hasEffect(MobEffects.RESISTANCE) && bear.getTarget() == attacker;
		}, "protective instinct should buff the bear and send it at the attacker");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- enderman

	private void enderman() {
		UUID[] ids = server(server -> {
			Mob enderman = pet(server, EntityTypes.ENDERMAN, -2.0, 2.0);
			return new UUID[]{enderman.getUUID(), victim(server, EntityTypes.VINDICATOR, 6.0, 9.0).getUUID()};
		});
		check(server -> ((Enderman) mob(server, ids[0])).isSensitiveToWater(), "an enderman is hurt by water without rain ward");
		server(server -> {
			grant(mob(server, ids[0]), "shadow_step", 1, "void_pocket", 1, "rain_ward", 1);
			return null;
		});
		check(server -> !((Enderman) mob(server, ids[0])).isSensitiveToWater(), "rain ward should keep water from hurting the enderman");
		context.waitTicks(2);
		server(server -> {
			mob(server, ids[0]).setTarget((LivingEntity) mob(server, ids[1]));
			return null;
		});
		context.waitTicks(3);
		check(server -> mob(server, ids[0]).distanceTo(mob(server, ids[1])) < 3.0F, "shadow step should take the enderman next to a far target");
		check(server -> {
			Mob enderman = mob(server, ids[0]);
			LivingEntity victim = (LivingEntity) mob(server, ids[1]);
			float first = PetAbilities.modifyDamage(victim, level(server), level(server).damageSources().mobAttack(enderman), 4.0F);
			float second = PetAbilities.modifyDamage(victim, level(server), level(server).damageSources().mobAttack(enderman), 4.0F);
			return near(first, 8.0F) && near(second, 4.0F);
		}, "the hit after a shadow step should deal double damage, once");

		check(server -> {
			ServerPlayer player = player(server);
			return PetKindEvents.interact(player, mob(server, ids[0])) && player.containerMenu instanceof ChestMenu chest
					&& chest.getContainer() == player.getEnderChestInventory();
		}, "void pocket should open the owner's ender chest");
		context.waitTicks(10);
		context.takeScreenshot("fighters_void_pocket");
		server(server -> {
			player(server).closeContainer();
			return null;
		});
		cleanup(ids);
	}

	// ---------------------------------------------------------------- slime

	private void slime() {
		UUID[] ids = server(server -> {
			Mob slime = pet(server, EntityTypes.SLIME, 0.0, 4.0);
			((AbstractCubeMob) slime).setSize(4, true);
			PetLevels.refresh(slime);
			slime.setHealth(slime.getMaxHealth());
			return new UUID[]{slime.getUUID(), victim(server, EntityTypes.ZOMBIE, 0.0, 4.0).getUUID()};
		});
		context.waitTicks(2);
		server(server -> {
			mob(server, ids[0]).setTarget((LivingEntity) mob(server, ids[1]));
			return null;
		});
		context.waitTicks(20);
		check(server -> {
			LivingEntity zombie = (LivingEntity) mob(server, ids[1]);
			return zombie.getHealth() < zombie.getMaxHealth();
		}, "a pet slime should hurt the mob it fights by touch");
		check(server -> player(server).getHealth() == player(server).getMaxHealth(), "the pet slime should not hurt its owner");

		// Crush, split and sticky body.
		server(server -> {
			Mob slime = mob(server, ids[0]);
			LivingEntity zombie = (LivingEntity) mob(server, ids[1]);
			zombie.setHealth(zombie.getMaxHealth());
			zombie.removeAllEffects();
			grant(slime, "crush", 1, "split", 1, "sticky_body", 1);
			slime.teleportTo(slime.getX(), slime.getY() + 2.5, slime.getZ());
			return null;
		});
		context.waitTicks(30);
		check(server -> {
			MobEffectInstance slow = ((LivingEntity) mob(server, ids[1])).getEffect(MobEffects.SLOWNESS);
			return slow != null && slow.getAmplifier() == 1;
		}, "crush should slow the enemy the slime lands on");
		check(server -> minions(server, EntityTypes.SLIME).size() == 2, "split should bud off two slimes");
		check(server -> minions(server, EntityTypes.SLIME).stream().allMatch(minion -> ((AbstractCubeMob) minion).getSize() == 2
				&& Pets.teamOf(minion) != null && Pets.teamOf(minion).equals(player(server).getUUID())), "the split slimes should be small allies");
		context.takeScreenshot("fighters_slime_split");
		check(server -> {
			Mob zombie = mob(server, ids[1]);
			Mob slime = mob(server, ids[0]);
			boolean readyBefore = PetCooldowns.ready(slime, PetStat.STICKY_BODY);
			boolean hurt = slime.hurtServer(level(server), level(server).damageSources().mobAttack(zombie), 1.0F);
			MobEffectInstance slow = zombie.getEffect(MobEffects.SLOWNESS);
			boolean ok = slow != null && slow.getAmplifier() == 3 && zombie.hasEffect(MobEffects.WEAKNESS);
			if (!ok) {
				throw new AssertionError("sticky body: hurt=" + hurt + " slow=" + slow + " weak=" + zombie.hasEffect(MobEffects.WEAKNESS)
						+ " stat=" + PetSkills.stat(slime, PetStat.STICKY_BODY) + " health=" + slime.getHealth() + " readyBefore=" + readyBefore + " readyAfter=" + PetCooldowns.ready(slime, PetStat.STICKY_BODY) + " downed=" + PetDowned.isDowned(slime));
			}
			return true;
		}, "sticky body should trap melee attackers");
		server(server -> {
			minions(server, EntityTypes.SLIME).forEach(minion -> minion.kill(level(server)));
			return null;
		});
		context.waitTicks(25);
		check(server -> level(server).getEntitiesOfClass(AbstractCubeMob.class, player(server).getBoundingBox().inflate(32.0),
				slime -> slime.isAlive() && !Pets.isPet(slime)).isEmpty(), "a dying split slime should not leave wild slimes behind");
		cleanup(ids);
	}

	/** Slimes jump where they face and ignore paths: a pet slime is steered to its owner. */
	private void slimeFollows() {
		UUID id = server(server -> {
			Mob slime = pet(server, EntityTypes.SLIME, 14.0, 0.0);
			((AbstractCubeMob) slime).setSize(2, true);
			Pets.setOrder(slime, PetOrder.FOLLOW);
			return slime.getUUID();
		});
		context.waitTicks(200);
		check(server -> {
			Mob slime = mob(server, id);
			float distance = slime.distanceTo(player(server));
			if (distance >= 6.0F) {
				throw new AssertionError("a pet slime should hop after its owner: distance=" + distance + " order=" + Pets.getOrder(slime)
						+ " control=" + slime.getMoveControl().getClass().getName() + " goals=" + ((MobAccessor) slime).cmsj$getGoalSelector()
						.getAvailableGoals().stream().filter(goal -> goal.isRunning()).map(goal -> goal.getGoal().getClass().getSimpleName()).toList()
						+ " target=" + slime.getTarget() + " onGround=" + slime.onGround() + " pos=" + slime.position() + " player=" + player(server).position());
			}
			return true;
		}, "a pet slime should hop after its owner");
		cleanup(new UUID[]{id});
	}

	/** A pet slime that would die splits for 10 s, can't be stored meanwhile, and joins with the health its pieces kept. */
	private void slimeSplits() {
		UUID[] ids = server(server -> {
			Mob slime = pet(server, EntityTypes.SLIME, 0.0, 4.0);
			((AbstractCubeMob) slime).setSize(4, true);
			PetLevels.refresh(slime);
			slime.setHealth(slime.getMaxHealth());
			return new UUID[]{slime.getUUID(), victim(server, EntityTypes.ZOMBIE, 3.0, 6.0).getUUID()};
		});
		check(server -> {
			Mob slime = mob(server, ids[0]);
			slime.hurtServer(level(server), level(server).damageSources().mobAttack(mob(server, ids[1])), 1000.0F);
			return SlimeSplit.isSplit(slime) && slime.isAlive() && slime.isInvisible() && !PetDowned.isDowned(slime);
		}, "a pet slime that would die should split instead");
		check(server -> {
			List<Mob> pieces = minions(server, EntityTypes.SLIME);
			return pieces.size() >= 2 && pieces.size() <= 4 && pieces.stream().allMatch(piece -> ((AbstractCubeMob) piece).getSize() == 2
					&& player(server).getUUID().equals(Pets.teamOf(piece)));
		}, "the slime should split into 2 to 4 smaller allied slimes");
		check(server -> {
			PetKeeper.store(player(server), ids[0]);
			return server.overworld().getEntity(ids[0]) != null
					&& !PetRoster.find(player(server), ids[0]).orElseThrow().stored();
		}, "a split slime should not be stored");
		context.takeScreenshot("fighters_slime_pieces");
		// Every piece keeps half its health: the slime comes back with half its health.
		server(server -> {
			for (Mob piece : minions(server, EntityTypes.SLIME)) {
				piece.setHealth(piece.getMaxHealth() / 2.0F);
				Pets.setHunger(piece, 0.0F); // no regeneration while waiting
			}
			return null;
		});
		context.waitTicks(SlimeSplit.SPLIT_TICKS + 5);
		check(server -> {
			Mob slime = mob(server, ids[0]);
			boolean ok = !SlimeSplit.isSplit(slime) && !slime.isInvisible() && near(slime.getHealth(), slime.getMaxHealth() / 2.0F)
					&& minions(server, EntityTypes.SLIME).isEmpty();
			if (!ok) {
				throw new AssertionError("join: split=" + SlimeSplit.isSplit(slime) + " invisible=" + slime.isInvisible() + " health="
						+ slime.getHealth() + "/" + slime.getMaxHealth() + " pieces=" + minions(server, EntityTypes.SLIME).size());
			}
			return true;
		}, "the pieces should join again, giving back the health they kept");

		// When every piece falls, the slime goes down like any pet.
		server(server -> {
			Mob slime = mob(server, ids[0]);
			slime.setHealth(slime.getMaxHealth());
			slime.hurtServer(level(server), level(server).damageSources().mobAttack(mob(server, ids[1])), 1000.0F);
			minions(server, EntityTypes.SLIME).forEach(piece -> piece.kill(level(server)));
			return null;
		});
		context.waitTicks(3);
		check(server -> {
			Mob slime = mob(server, ids[0]);
			if (!PetDowned.isDowned(slime) || slime.isInvisible()) {
				throw new AssertionError("a slime whose pieces all fell should go down: downed=" + PetDowned.isDowned(slime)
						+ " split=" + SlimeSplit.isSplit(slime) + " invisible=" + slime.isInvisible() + " health=" + slime.getHealth()
						+ " pos=" + slime.position() + " player=" + player(server).position() + " allSlimes=" + level(server).getEntities(EntityTypes.SLIME, e -> true).stream().map(e -> e.position() + "/" + PetMinions.isMinion(e) + "/" + e.isAlive()).toList()
						+ " pieces=" + minions(server, EntityTypes.SLIME).size() + " slimes=" + level(server).getEntitiesOfClass(AbstractCubeMob.class,
						player(server).getBoundingBox().inflate(32.0)).size());
			}
			return true;
		}, "a slime whose pieces all fell should go down");
		check(server -> level(server).getEntitiesOfClass(AbstractCubeMob.class, player(server).getBoundingBox().inflate(32.0),
				slime -> slime.isAlive() && !Pets.isPet(slime)).isEmpty(), "dead pieces should not leave wild slimes");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- evoker

	private void evoker() {
		UUID[] ids = server(server -> {
			Mob evoker = pet(server, EntityTypes.EVOKER, -2.0, 3.0);
			return new UUID[]{evoker.getUUID(), victim(server, EntityTypes.VINDICATOR, 2.0, 6.0).getUUID()};
		});
		// Fangs are halved at level 1, like arrows.
		check(server -> {
			Mob evoker = mob(server, ids[0]);
			LivingEntity victim = (LivingEntity) mob(server, ids[1]);
			EvokerFangs fangs = new EvokerFangs(level(server), victim.getX(), victim.getY(), victim.getZ(), 0.0F, 1000, evoker);
			return near(PetAbilities.modifyDamage(victim, level(server), level(server).damageSources().indirectMagic(fangs, evoker), 6.0F), 3.0F);
		}, "a level 1 evoker's fangs should deal half damage");

		// A vex it summons fights for the owner; with Legion two more come.
		server(server -> {
			grant(mob(server, ids[0]), "fang_storm", 1, "legion", 1, "undying_pact", 1);
			return null;
		});
		UUID vexId = server(server -> {
			Mob evoker = mob(server, ids[0]);
			Vex vex = EntityTypes.VEX.create(level(server), EntitySpawnReason.MOB_SUMMONED);
			vex.snapTo(evoker.getX(), evoker.getY() + 1.0, evoker.getZ(), 0.0F, 0.0F);
			vex.setOwner(evoker);
			vex.setLimitedLife(600);
			level(server).addFreshEntity(vex);
			return vex.getUUID();
		});
		check(server -> {
			Mob vex = mob(server, vexId);
			return PetMinions.isMinion(vex) && player(server).getUUID().equals(Pets.teamOf(vex)) && vex.getTarget() != player(server);
		}, "a vex summoned by a pet evoker should fight for the owner");
		context.waitTicks(3);
		check(server -> minions(server, EntityTypes.VEX).size() == 3, "legion should bring two more vexes");
		context.takeScreenshot("fighters_evoker_legion");
		server(server -> {
			minions(server, EntityTypes.VEX).forEach(Entity::discard);
			return null;
		});

		// Fang storm: a ring of fangs around whoever the fangs bite.
		check(server -> {
			Mob evoker = mob(server, ids[0]);
			LivingEntity victim = (LivingEntity) mob(server, ids[1]);
			EvokerFangs fangs = new EvokerFangs(level(server), victim.getX(), victim.getY(), victim.getZ(), 0.0F, 1000, evoker);
			victim.hurtServer(level(server), level(server).damageSources().indirectMagic(fangs, evoker), 2.0F);
			return level(server).getEntitiesOfClass(EvokerFangs.class, victim.getBoundingBox().inflate(3.0)).size() == EvokerKind.FANG_STORM_COUNT;
		}, "fang storm should raise a ring of fangs");
		context.waitTicks(8);
		context.takeScreenshot("fighters_fang_storm");

		// Undying pact: a deadly blow leaves the owner standing.
		check(server -> {
			ServerPlayer player = player(server);
			player.hurtServer(level(server), level(server).damageSources().generic(), 1000.0F);
			boolean saved = player.isAlive() && player.getHealth() >= 1.0F && player.hasEffect(MobEffects.REGENERATION);
			player.removeAllEffects();
			player.setHealth(player.getMaxHealth());
			return saved;
		}, "undying pact should save the owner from death");
		server(server -> {
			for (EvokerFangs fangs : level(server).getEntitiesOfClass(EvokerFangs.class, player(server).getBoundingBox().inflate(32.0))) {
				fangs.discard();
			}
			return null;
		});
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

	private static Mob pet(MinecraftServer server, EntityType<? extends Mob> type, double dx, double dz) {
		ServerPlayer player = player(server);
		Mob mob = type.create(player.level(), EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX() + dx, player.getY(), player.getZ() + dz, 180.0F, 0.0F);
		player.level().addFreshEntity(mob);
		Pets.makePet(mob, player);
		Pets.setOrder(mob, PetOrder.STAY);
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

	private static List<Mob> minions(MinecraftServer server, EntityType<? extends Mob> type) {
		ServerPlayer player = player(server);
		return level(server).getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32.0),
				mob -> mob.getType() == type && PetMinions.isMinion(mob) && mob.isAlive());
	}

	/** Gives the pet exactly these skills ({@code node, rank, node, rank…}). */
	private static void grant(Mob pet, Object... nodeRanks) {
		PetData data = Pets.get(pet);
		Map<String, Integer> skills = new HashMap<>(data.skills());
		for (int i = 0; i < nodeRanks.length; i += 2) {
			skills.put((String) nodeRanks[i], (Integer) nodeRanks[i + 1]);
		}
		pet.setAttached(PetAttachments.PET, data.withSkills(skills));
		PetSkills.apply(pet, false);
	}

	private static boolean near(float value, float expected) {
		return Math.abs(value - expected) < 0.01F;
	}
}
