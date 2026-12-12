package com.cmsj.gametest;

import com.cmsj.item.CollarTier;
import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.goal.PetAggressiveTargetGoal;
import com.cmsj.pet.kind.combat.VexKind;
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
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The fourth batch, the illagers: pillager, vindicator, vex and the ravager, a combat pet its owner can ride. */
public class PetIllagersGameTest implements FabricClientGameTest {
	private static final List<EntityType<? extends Mob>> BATCH = List.of(EntityTypes.PILLAGER, EntityTypes.VINDICATOR, EntityTypes.VEX,
			EntityTypes.RAVAGER);
	private static final List<String> TREES = List.of("pillager", "vindicator", "vex", "ravager");
	private static final List<CollarTier> COLLARS = List.of(CollarTier.IRON, CollarTier.DIAMOND, CollarTier.DIAMOND, CollarTier.NETHERITE);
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
			pillager();
			vindicator();
			vex();
			ravager();
		}
	}

	// ---------------------------------------------------------------- the batch

	private void batch() {
		for (int i = 0; i < BATCH.size(); i++) {
			EntityType<? extends Mob> type = BATCH.get(i);
			String treeId = TREES.get(i);
			CollarTier collar = COLLARS.get(i);
			SkillTree tree = SkillTrees.get(treeId);
			check(server -> BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type).is(Pets.CAPTURABLE) && PetProfiles.get(type).collar() == collar,
					type + " should be capturable with the " + collar + " collar");
			UUID id = server(server -> pet(server, type, 0.0, 4.0).getUUID());
			PetCategory category = PetCategory.COMBAT;
			boolean equipment = type != EntityTypes.RAVAGER;
			check(server -> {
				Mob pet = mob(server, id);
				return pet.isAlive() && PetCategory.of(pet) == category && PetSkills.tree(pet).id().equals(treeId)
						&& tree.nodes().stream().filter(node -> node.tier() == 3).count() == 3 && Pets.hasEquipment(pet) == equipment
						&& !(pet instanceof Raider raider && raider.canJoinRaid());
			}, type + " should be a " + category + " pet with its own tree" + (equipment ? " and equipment slots" : ""));
			cleanup(new UUID[]{id});
		}
	}

	// ---------------------------------------------------------------- pillager

	private void pillager() {
		UUID[] ids = server(server -> {
			Mob pillager = pet(server, EntityTypes.PILLAGER, 0.0, 3.0);
			grant(pillager, "formation", 1, "war_banner", 1, "war_fireworks", 1);
			pillager.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.BANNER.pick(DyeColor.WHITE)));
			Mob comrade = pet(server, EntityTypes.VINDICATOR, 2.0, 3.0);
			Mob zombie = pet(server, EntityTypes.ZOMBIE, -2.0, 3.0);
			Mob target = victim(server, EntityTypes.VINDICATOR, 0.0, 7.0);
			Mob bystander = victim(server, EntityTypes.VINDICATOR, 1.5, 7.0);
			return new UUID[]{pillager.getUUID(), comrade.getUUID(), zombie.getUUID(), target.getUUID(), bystander.getUUID()};
		});
		context.waitTicks(25);
		check(server -> mob(server, ids[0]).getArmorValue() >= 2, "formation should give 2 armor for the vindicator");
		check(server -> near(lost(server, mob(server, ids[3]), server.overworld().damageSources().mobAttack(mob(server, ids[2])), HIT), HIT * 1.1F),
				"the war banner should make the zombie hit 10% harder");
		String fireworks = server(server -> {
			Mob pillager = mob(server, ids[0]);
			LivingEntity target = mob(server, ids[3]);
			LivingEntity bystander = mob(server, ids[4]);
			bystander.setHealth(bystander.getMaxHealth());
			for (int i = 0; i < 3; i++) {
				lost(server, target, arrow(server, pillager), 1.0F);
			}
			float before = bystander.getHealth();
			target.damageCooldownTime = 0;
			target.hurtServer(server.overworld(), arrow(server, pillager), 1.0F);
			return bystander.getHealth() < before ? null : "bystander " + bystander.getHealth();
		});
		if (fireworks != null) {
			throw new AssertionError("the 4th bolt should burst into fireworks: " + fireworks);
		}
		cleanup(ids);
	}

	// ---------------------------------------------------------------- vindicator

	private void vindicator() {
		UUID[] ids = server(server -> {
			Mob vindicator = pet(server, EntityTypes.VINDICATOR, 0.0, 3.0);
			grant(vindicator, "fierce_axe", 1, "onslaught", 1, "breacher", 1);
			Mob target = victim(server, EntityTypes.VINDICATOR, 0.0, 9.0);
			return new UUID[]{vindicator.getUUID(), target.getUUID()};
		});
		String fierce = server(server -> {
			Mob vindicator = mob(server, ids[0]);
			LivingEntity target = mob(server, ids[1]);
			int crits = 0;
			int plain = 0;
			for (int i = 0; i < 60; i++) {
				float hit = lost(server, target, server.overworld().damageSources().mobAttack(vindicator), HIT);
				if (near(hit, HIT * 1.5F)) {
					crits++;
				} else if (near(hit, HIT)) {
					plain++;
				}
			}
			return crits > 0 && plain > crits && crits + plain == 60 ? null : crits + " crits, " + plain + " plain";
		});
		if (fierce != null) {
			throw new AssertionError("fierce axe should crit now and then for x1.5: " + fierce);
		}
		context.waitTicks(3);
		server(server -> {
			mob(server, ids[0]).setTarget(mob(server, ids[1]));
			return null;
		});
		context.waitTicks(5);
		check(server -> mob(server, ids[0]).hasEffect(MobEffects.RESISTANCE), "onslaught should give Resistance when charging");
		// Breacher: an iron door where it stands opens, and closes once nobody is in it.
		BlockPos door = server(server -> {
			Mob vindicator = mob(server, ids[0]);
			vindicator.setTarget(null);
			BlockPos pos = vindicator.blockPosition();
			BlockState lower = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
			server.overworld().setBlockAndUpdate(pos, lower.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
			server.overworld().setBlockAndUpdate(pos.above(), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
			return pos;
		});
		context.waitTicks(4);
		check(server -> server.overworld().getBlockState(door).getValue(DoorBlock.OPEN), "breacher should open the iron door");
		server(server -> {
			mob(server, ids[0]).discard();
			return null;
		});
		context.waitTicks(60);
		check(server -> !server.overworld().getBlockState(door).getValue(DoorBlock.OPEN), "the vindicator should close the door behind it");
		server(server -> {
			server.overworld().setBlockAndUpdate(door.above(), Blocks.AIR.defaultBlockState());
			server.overworld().setBlockAndUpdate(door, Blocks.AIR.defaultBlockState());
			return null;
		});
		cleanup(ids);
	}

	// ---------------------------------------------------------------- vex

	private void vex() {
		UUID[] ids = server(server -> {
			ServerPlayer player = player(server);
			Vex vex = EntityTypes.VEX.create(player.level(), EntitySpawnReason.COMMAND);
			vex.snapTo(player.getX(), player.getY() + 1.0, player.getZ() + 3.0, 0.0F, 0.0F);
			vex.setLimitedLife(5);
			player.level().addFreshEntity(vex);
			Pets.makePet(vex, player);
			Pets.setOrder(vex, PetOrder.STAY);
			Mob target = victim(server, EntityTypes.VINDICATOR, 0.0, 6.0);
			target.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
			return new UUID[]{vex.getUUID(), target.getUUID()};
		});
		context.waitTicks(40);
		check(server -> mob(server, ids[0]).isAlive() && mob(server, ids[0]).getHealth() >= mob(server, ids[0]).getMaxHealth(),
				"a pet vex should never fade away");
		check(server -> {
			Mob vex = mob(server, ids[0]);
			boolean before = VexKind.phases(vex);
			grant(vex, "phase", 1);
			return !before && VexKind.phases(vex);
		}, "only with phase should a pet vex fly through walls");
		String blade = server(server -> {
			Mob vex = mob(server, ids[0]);
			LivingEntity target = mob(server, ids[1]);
			float plain = lost(server, target, server.overworld().damageSources().mobAttack(vex), HIT);
			grant(vex, "phantom_blade", 1);
			float pierced = lost(server, target, server.overworld().damageSources().mobAttack(vex), HIT);
			return pierced > plain * 1.05F ? null : plain + " then " + pierced;
		});
		if (blade != null) {
			throw new AssertionError("phantom blade should pierce part of the armor: " + blade);
		}
		String ethereal = server(server -> {
			Mob vex = mob(server, ids[0]);
			grant(vex, "ethereal", 1);
			int dodged = 0;
			for (int i = 0; i < 100; i++) {
				if (lost(server, vex, server.overworld().damageSources().magic(), 1.0F) == 0.0F) {
					dodged++;
				}
			}
			return dodged >= 10 && dodged <= 45 ? null : dodged + " dodged";
		});
		if (ethereal != null) {
			throw new AssertionError("ethereal should dodge about a quarter of the hits: " + ethereal);
		}
		cleanup(ids);
	}

	// ---------------------------------------------------------------- ravager

	private void ravager() {
		UUID[] ids = server(server -> {
			Mob ravager = pet(server, EntityTypes.RAVAGER, 0.0, 4.0);
			only(ravager, "war_plating");
			Mob raider = victim(server, EntityTypes.VINDICATOR, 0.0, 7.5);
			return new UUID[]{ravager.getUUID(), raider.getUUID()};
		});
		context.waitTicks(2);
		check(server -> ((MobAccessor) mob(server, ids[0])).cmsj$getTargetSelector().getAvailableGoals().stream()
				.anyMatch(goal -> goal.getGoal() instanceof PetAggressiveTargetGoal), "the ravager should pick fights like a combat pet");

		// It really fights: following its owner, it goes for a zombie nearby and hurts it.
		UUID zombie = server(server -> {
			Mob prey = EntityTypes.ZOMBIE.create(server.overworld(), EntitySpawnReason.COMMAND);
			Mob ravager = mob(server, ids[0]);
			prey.snapTo(ravager.getX() + 3.0, ravager.getY(), ravager.getZ(), 0.0F, 0.0F);
			prey.setNoAi(true);
			server.overworld().addFreshEntity(prey);
			Pets.setOrder(ravager, PetOrder.FOLLOW);
			return prey.getUUID();
		});
		context.waitTicks(80);
		check(server -> {
			Entity prey = server.overworld().getEntity(zombie);
			return !(prey instanceof LivingEntity living) || !living.isAlive() || living.getHealth() < living.getMaxHealth();
		}, "the ravager pet should attack a hostile mob on its own");
		server(server -> {
			Entity prey = server.overworld().getEntity(zombie);
			if (prey != null) {
				prey.discard();
			}
			Mob ravager = mob(server, ids[0]);
			Pets.setOrder(ravager, PetOrder.STAY);
			ravager.setTarget(null);
			ravager.snapTo(player(server).getX(), player(server).getY(), player(server).getZ() + 4.0, 180.0F, 0.0F);
			Mob raider = mob(server, ids[1]);
			raider.setHealth(raider.getMaxHealth());
			return null;
		});
		context.waitTicks(3);
		check(server -> {
			Mob ravager = mob(server, ids[0]);
			return near(lost(server, ravager, server.overworld().damageSources().mobAttack(mob(server, ids[1])), HIT), HIT * 0.7F)
					&& ravager.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 1.0;
		}, "war plating should take 30% off melee and stop knockback");
		check(server -> {
			useItem(server, mob(server, ids[0]), ItemStack.EMPTY);
			return player(server).getVehicle() == mob(server, ids[0]) && mob(server, ids[0]).getControllingPassenger() == player(server);
		}, "the owner should ride and steer the ravager");
		server(server -> {
			Mob ravager = mob(server, ids[0]);
			grant(ravager, "war_mount", 1);
			LivingEntity raider = mob(server, ids[1]);
			raider.setHealth(raider.getMaxHealth());
			player(server).setLastHurtMob(raider);
			return null;
		});
		context.waitTicks(25);
		check(server -> mob(server, ids[1]).getHealth() < mob(server, ids[1]).getMaxHealth(), "war mount should gore what the owner attacked");
		server(server -> {
			Mob ravager = mob(server, ids[0]);
			only(ravager, "war_roar");
			LivingEntity raider = mob(server, ids[1]);
			raider.setHealth(raider.getMaxHealth());
			raider.damageCooldownTime = 0;
			return null;
		});
		context.waitTicks(3);
		check(server -> mob(server, ids[1]).getHealth() < mob(server, ids[1]).getMaxHealth(), "war roar should hurt the enemies around");
		server(server -> {
			player(server).stopRiding();
			return null;
		});
		cleanup(ids);
	}

	private static DamageSource arrow(MinecraftServer server, Mob shooter) {
		AbstractArrow arrow = ProjectileUtil.getMobArrow(shooter, new ItemStack(Items.ARROW), 1.0F, new ItemStack(Items.CROSSBOW));
		return server.overworld().damageSources().arrow(arrow, shooter);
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
