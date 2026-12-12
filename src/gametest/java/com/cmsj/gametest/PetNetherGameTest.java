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
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The third batch, the Nether: piglin, piglin brute, zombified piglin, hoglin, zoglin and ghast. */
public class PetNetherGameTest implements FabricClientGameTest {
	private static final List<EntityType<? extends Mob>> BATCH = List.of(EntityTypes.PIGLIN, EntityTypes.PIGLIN_BRUTE,
			EntityTypes.ZOMBIFIED_PIGLIN, EntityTypes.HOGLIN, EntityTypes.ZOGLIN, EntityTypes.GHAST);
	private static final List<String> TREES = List.of("piglin", "piglin_brute", "zombified_piglin", "hoglin", "zoglin", "ghast");
	private static final List<CollarTier> COLLARS = List.of(CollarTier.IRON, CollarTier.DIAMOND, CollarTier.IRON, CollarTier.IRON,
			CollarTier.DIAMOND, CollarTier.DIAMOND);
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
			brain();
			piglin();
			piglinBrute();
			zombifiedPiglin();
			hoglin();
			zoglin();
			ghast();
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
			boolean equipment = type == EntityTypes.PIGLIN || type == EntityTypes.PIGLIN_BRUTE || type == EntityTypes.ZOMBIFIED_PIGLIN;
			check(server -> {
				Mob pet = mob(server, id);
				return pet.isAlive() && PetCategory.of(pet) == PetCategory.COMBAT && PetSkills.tree(pet).id().equals(treeId)
						&& tree.nodes().stream().filter(node -> node.tier() == 3).count() == 3 && Pets.hasEquipment(pet) == equipment;
			}, type + " should be a combat pet with its own tree" + (equipment ? " and equipment slots" : ""));
			cleanup(new UUID[]{id});
		}
	}

	/** The brain bridge: the brain fights the pet goals' target, never turns zombie, and walks back to the owner. */
	private void brain() {
		UUID[] ids = server(server -> {
			Mob piglin = pet(server, EntityTypes.PIGLIN, 0.0, 3.0);
			Mob raider = victim(server, EntityTypes.VINDICATOR, 0.0, 6.0);
			Mob walker = pet(server, EntityTypes.HOGLIN, 16.0, 0.0);
			Pets.setOrder(walker, PetOrder.FOLLOW);
			return new UUID[]{piglin.getUUID(), raider.getUUID(), walker.getUUID()};
		});
		// The stay order clears the target when it starts, on the first tick.
		context.waitTicks(3);
		server(server -> {
			mob(server, ids[0]).setTarget(mob(server, ids[1]));
			return null;
		});
		context.waitTicks(5);
		check(server -> mob(server, ids[0]).getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == mob(server, ids[1]),
				"the piglin's brain should attack the target its pet goals chose");
		check(server -> !((AbstractPiglin) mob(server, ids[0])).isConverting(), "a pet piglin should never turn into a zombie");
		server(server -> {
			mob(server, ids[0]).setTarget(null);
			return null;
		});
		context.waitTicks(5);
		check(server -> mob(server, ids[0]).getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).isEmpty(),
				"without a target from the pet goals, the brain should stop attacking");
		context.waitTicks(100);
		check(server -> mob(server, ids[2]).distanceTo(player(server)) < 10.0F, "a hoglin following its owner should walk back to them");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- piglin

	private void piglin() {
		UUID[] ids = server(server -> {
			Mob piglin = pet(server, EntityTypes.PIGLIN, 0.0, 3.0);
			grant(piglin, "golden_edge", 1, "barter", 1);
			piglin.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
			Mob target = victim(server, EntityTypes.VINDICATOR, 0.0, 5.0);
			return new UUID[]{piglin.getUUID(), target.getUUID()};
		});
		check(server -> near(lost(server, mob(server, ids[1]), server.overworld().damageSources().mobAttack(mob(server, ids[0])), HIT), HIT + 3.0F),
				"golden edge should add 3 damage with a golden sword");
		server(server -> {
			ItemStack sword = mob(server, ids[0]).getMainHandItem();
			sword.setDamageValue(10);
			return null;
		});
		context.waitTicks(25);
		check(server -> !mob(server, ids[0]).getMainHandItem().isDamaged(), "golden edge should keep the golden sword repaired");
		check(server -> {
			ServerPlayer player = player(server);
			player.getInventory().clearContent();
			useItem(server, mob(server, ids[0]), new ItemStack(Items.GOLD_INGOT));
			return !player.getInventory().isEmpty();
		}, "barter should give the owner barter loot");
		String gleam = server(server -> {
			Mob piglin = mob(server, ids[0]);
			only(piglin, "golden_gleam");
			piglin.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
			piglin.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
			float hit = lost(server, piglin, server.overworld().damageSources().magic(), HIT);
			return near(hit, HIT * 0.9F) ? null : "lost " + hit;
		});
		if (gleam != null) {
			throw new AssertionError("golden gleam should take 5% off per golden piece: " + gleam);
		}
		server(server -> {
			player(server).getInventory().clearContent();
			return null;
		});
		cleanup(ids);
	}

	// ---------------------------------------------------------------- piglin brute

	private void piglinBrute() {
		UUID[] ids = server(server -> {
			Mob brute = pet(server, EntityTypes.PIGLIN_BRUTE, 0.0, 3.0);
			only(brute, "unshaken");
			Mob target = victim(server, EntityTypes.VINDICATOR, 0.0, 5.0);
			target.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
			Mob bystander = victim(server, EntityTypes.ZOMBIE, 3.0, 5.0);
			return new UUID[]{brute.getUUID(), target.getUUID(), bystander.getUUID()};
		});
		// Armor counts once the target has ticked with it.
		context.waitTicks(2);
		String axe = server(server -> {
			Mob brute = mob(server, ids[0]);
			LivingEntity target = mob(server, ids[1]);
			float plain = lost(server, target, server.overworld().damageSources().mobAttack(brute), HIT);
			grant(brute, "axe_blow", 1);
			float blow = lost(server, target, server.overworld().damageSources().mobAttack(brute), HIT);
			// Armor reduction is not linear, so the 20% before armor lands a little above 20% after it.
			return blow > plain * 1.15F ? null : plain + " then " + blow;
		});
		if (axe != null) {
			throw new AssertionError("axe blow should hit armored targets 20% harder: " + axe);
		}
		server(server -> {
			Mob brute = mob(server, ids[0]);
			grant(brute, "bastion_guard", 1);
			brute.setTarget(mob(server, ids[1]));
			brute.setHealth(brute.getMaxHealth() / 4.0F);
			return null;
		});
		context.waitTicks(15);
		check(server -> mob(server, ids[2]).getTarget() == mob(server, ids[0]), "bastion guard should draw the zombie on the brute");
		check(server -> mob(server, ids[0]).hasEffect(MobEffects.RESISTANCE)
				&& mob(server, ids[0]).getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 1.0, "unshaken should kick in below half health");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- zombified piglin

	private void zombifiedPiglin() {
		UUID[] ids = server(server -> {
			Mob piglin = pet(server, EntityTypes.ZOMBIFIED_PIGLIN, 0.0, 3.0);
			grant(piglin, "nether_horde", 1, "collective_rage", 1, "golden_meat", 1);
			Mob buddy = pet(server, EntityTypes.ZOMBIFIED_PIGLIN, 2.0, 3.0);
			Mob raider = victim(server, EntityTypes.VINDICATOR, 0.0, 5.0);
			return new UUID[]{piglin.getUUID(), buddy.getUUID(), raider.getUUID()};
		});
		check(server -> near(lost(server, mob(server, ids[2]), server.overworld().damageSources().mobAttack(mob(server, ids[0])), HIT), HIT * 1.1F),
				"nether horde should add 10% for the other zombified piglin");
		server(server -> {
			Mob piglin = mob(server, ids[0]);
			piglin.hurtServer(server.overworld(), server.overworld().damageSources().mobAttack(mob(server, ids[2])), 1.0F);
			return null;
		});
		check(server -> mob(server, ids[1]).getTarget() == mob(server, ids[2]), "collective rage should send the pack on the attacker");
		check(server -> {
			Mob piglin = mob(server, ids[0]);
			piglin.setHealth(5.0F);
			useItem(server, piglin, new ItemStack(Items.GOLD_NUGGET));
			return near(piglin.getHealth(), 8.0F);
		}, "golden meat: a gold nugget should heal 3");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- hoglin

	private void hoglin() {
		UUID[] ids = server(server -> {
			Mob hoglin = pet(server, EntityTypes.HOGLIN, 0.0, 3.0);
			grant(hoglin, "gore_toss", 1, "meat_feast", 1, "thick_leather", 1);
			Mob raider = victim(server, EntityTypes.VINDICATOR, 0.0, 6.0);
			return new UUID[]{hoglin.getUUID(), raider.getUUID()};
		});
		context.waitTicks(2);
		check(server -> {
			Mob hoglin = mob(server, ids[0]);
			return near(lost(server, hoglin, server.overworld().damageSources().mobAttack(mob(server, ids[1])), HIT), HIT * 0.85F)
					&& hoglin.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 1.0;
		}, "thick leather should take 15% off melee and stop knockback");
		server(server -> {
			LivingEntity raider = mob(server, ids[1]);
			raider.hurtServer(server.overworld(), server.overworld().damageSources().mobAttack(mob(server, ids[0])), 1.0F);
			raider.setDeltaMovement(0.0, 0.4, 0.0);
			return null;
		});
		// The toss is raised at the end of the server tick.
		context.waitTicks(1);
		String toss = server(server -> {
			double y = mob(server, ids[1]).getDeltaMovement().y;
			return y > 0.42 ? null : "motion " + y;
		});
		if (toss != null) {
			throw new AssertionError("gore toss should throw 50% higher: " + toss);
		}
		check(server -> {
			Mob hoglin = mob(server, ids[0]);
			for (int i = 0; i < 20; i++) {
				Mob prey = victim(server, EntityTypes.CHICKEN, -3.0, 3.0);
				prey.hurtServer(server.overworld(), server.overworld().damageSources().mobAttack(hoglin), 1000.0F);
			}
			return !server.overworld().getEntitiesOfClass(ItemEntity.class, hoglin.getBoundingBox().inflate(8.0),
					item -> item.getItem().is(Items.COOKED_PORKCHOP)).isEmpty();
		}, "meat feast should drop cooked porkchops now and then");
		server(server -> {
			for (ItemEntity item : server.overworld().getEntitiesOfClass(ItemEntity.class, player(server).getBoundingBox().inflate(16.0))) {
				item.discard();
			}
			return null;
		});
		cleanup(ids);
	}

	// ---------------------------------------------------------------- zoglin

	private void zoglin() {
		UUID[] ids = server(server -> {
			Mob zoglin = pet(server, EntityTypes.ZOGLIN, 0.0, 3.0);
			grant(zoglin, "blind_fury", 1, "terror", 1, "ravenous_undead", 1);
			Mob first = victim(server, EntityTypes.VINDICATOR, 0.0, 6.0);
			Mob second = victim(server, EntityTypes.VINDICATOR, 2.0, 6.0);
			return new UUID[]{zoglin.getUUID(), first.getUUID(), second.getUUID()};
		});
		check(server -> near(lost(server, mob(server, ids[1]), server.overworld().damageSources().mobAttack(mob(server, ids[0])), HIT), HIT * 1.16F),
				"blind fury should add 8% per enemy around");
		context.waitTicks(3);
		server(server -> {
			mob(server, ids[0]).setTarget(mob(server, ids[1]));
			return null;
		});
		context.waitTicks(25);
		check(server -> mob(server, ids[2]).hasEffect(MobEffects.SLOWNESS), "terror should slow the enemies around");
		check(server -> {
			Mob zoglin = mob(server, ids[0]);
			zoglin.setHealth(10.0F);
			LivingEntity prey = mob(server, ids[2]);
			prey.hurtServer(server.overworld(), server.overworld().damageSources().mobAttack(zoglin), 1000.0F);
			return !prey.isAlive() && zoglin.getHealth() >= 14.0F;
		}, "ravenous undead should heal 4 on a kill");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- ghast

	private void ghast() {
		UUID[] ids = server(server -> {
			Mob ghast = pet(server, EntityTypes.GHAST, 80.0, 0.0);
			grant(ghast, "sky_watch", 1, "rebound", 1);
			Pets.setOrder(ghast, PetOrder.FOLLOW);
			Mob raider = victim(server, EntityTypes.VINDICATOR, -6.0, 6.0);
			return new UUID[]{ghast.getUUID(), raider.getUUID()};
		});
		context.waitTicks(45);
		check(server -> mob(server, ids[0]).distanceTo(player(server)) < 14.0F, "a far ghast should appear above its owner");
		check(server -> mob(server, ids[1]).hasEffect(MobEffects.GLOWING), "sky watch should make the enemies around glow");
		UUID fireball = server(server -> {
			Mob ghast = mob(server, ids[0]);
			Mob raider = mob(server, ids[1]);
			Vec3 at = ghast.position().add(0.0, 2.0, 3.0);
			LargeFireball ball = new LargeFireball(server.overworld(), raider, new Vec3(0.0, 0.0, -1.0), 1);
			ball.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
			server.overworld().addFreshEntity(ball);
			return ball.getUUID();
		});
		context.waitTicks(1);
		check(server -> server.overworld().getEntity(fireball) instanceof LargeFireball ball && ball.getOwner() == mob(server, ids[0]),
				"rebound should send the fireball back as the ghast's own");
		cleanup(new UUID[]{ids[0], ids[1], fireball});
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
