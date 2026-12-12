package com.cmsj.gametest;

import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.skill.PetAbilities;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.kind.combat.SpiderKind;
import com.cmsj.pet.kind.combat.WitchKind;
import com.cmsj.pet.kind.mount.HorseKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The initial catalogue: every mob can be a pet, gets its own skill tree, leaves its owner alone, and each unique
 * (tier 3) ability works.
 */
public class PetCatalogGameTest implements FabricClientGameTest {
	private static final List<EntityType<? extends Mob>> CATALOGUE = List.of(EntityTypes.SKELETON, EntityTypes.CREEPER, EntityTypes.WOLF,
			EntityTypes.ZOMBIE, EntityTypes.SPIDER, EntityTypes.BLAZE, EntityTypes.BREEZE, EntityTypes.WITCH, EntityTypes.BEE, EntityTypes.FOX,
			EntityTypes.ALLAY, EntityTypes.HORSE);
	/** Ids of the trees under test: the trees load with the data packs, after this class. */
	private static final List<String> TREES = List.of("skeleton", "creeper", "wolf", "zombie",
			"spider", "blaze", "breeze", "witch", "bee", "fox", "allay",
			"horse");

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

			catalogue();
			wolf();
			zombie();
			spider();
			blaze();
			breeze();
			witch();
			bee();
			fox();
			allay();
			horse();
		}
	}

	// ---------------------------------------------------------------- catalogue

	private void catalogue() {
		Map<EntityType<?>, UUID> pets = new HashMap<>();
		for (int i = 0; i < CATALOGUE.size(); i++) {
			EntityType<? extends Mob> type = CATALOGUE.get(i);
			int index = i;
			check(server -> BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type).is(Pets.CAPTURABLE), type + " should be capturable");
			pets.put(type, server(server -> pet(server, type, -5.5 + index, 5.0).getUUID()));
		}
		// Different levels, so the name tags show every milestone colour.
		int[] levels = {1, 5, 10, 12, 20, 25, 30, 3, 8, 15, 29, 30};
		server(server -> {
			for (int i = 0; i < CATALOGUE.size(); i++) {
				PetLevels.setLevel((Mob) server.overworld().getEntity(pets.get(CATALOGUE.get(i))), levels[i]);
			}
			return null;
		});
		context.waitTicks(60);
		context.takeScreenshot("catalog_pets");
		UUID wolfId = pets.get(EntityTypes.WOLF);
		String tag = context.computeOnClient(minecraft -> {
			Entity wolf = minecraft.level.getEntity(wolfId);
			Component nameTag = minecraft.getEntityRenderDispatcher().getRenderer(wolf).createRenderState(wolf, 0.0F).nameTag;
			return nameTag == null ? "" : nameTag.getString();
		});
		if (!tag.endsWith(" 10")) {
			throw new AssertionError("the wolf's name tag should end with its level, was: " + tag);
		}
		for (int i = 0; i < CATALOGUE.size(); i++) {
			EntityType<? extends Mob> type = CATALOGUE.get(i);
			String treeId = TREES.get(i);
			SkillTree tree = SkillTrees.get(treeId);
			UUID id = pets.get(type);
			check(server -> {
				Mob pet = (Mob) server.overworld().getEntity(id);
				return pet != null && pet.isAlive() && Pets.isPet(pet) && PetSkills.tree(pet).id().equals(treeId) && pet.getTarget() != player(server);
			}, type + " should be a living pet with its own tree that leaves the owner alone");
		}
		check(server -> ((AbstractHorse) server.overworld().getEntity(pets.get(EntityTypes.HORSE))).isTamed(), "a pet horse should be tamed");
		check(server -> ((Mob) server.overworld().getEntity(pets.get(EntityTypes.ZOMBIE))).getAttributeValue(Attributes.SPAWN_REINFORCEMENTS_CHANCE) == 0.0,
				"a pet zombie should not call reinforcements");
		// Every tree has exactly one unique node per branch at tier 3.
		for (String treeId : TREES) {
			SkillTree tree = SkillTrees.get(treeId);
			check(server -> tree.nodes().stream().filter(node -> node.tier() == 3).count() == 3, tree.id() + " should have 3 unique nodes");
		}
		server(server -> {
			for (UUID id : pets.values()) {
				remove(server, id);
			}
			return null;
		});
	}

	// ---------------------------------------------------------------- wolf

	private void wolf() {
		UUID[] ids = server(server -> {
			Mob wolf = pet(server, EntityTypes.WOLF, 0.0, 3.0);
			Mob ally1 = pet(server, EntityTypes.WOLF, 1.0, 3.0);
			Mob ally2 = pet(server, EntityTypes.ZOMBIE, -1.0, 3.0);
			grant(wolf, "pack_hunter", 2, "alpha_howl", 1, "guardian", 1, "thick_fur", 2, "loyalty", 1);
			return new UUID[]{wolf.getUUID(), ally1.getUUID(), ally2.getUUID()};
		});
		// Pack hunter: +8% x2 ranks per other pet nearby (2 here) = x1.32.
		check(server -> {
			Mob wolf = mob(server, ids[0]);
			LivingEntity victim = victim(server, EntityTypes.VINDICATOR, 0.0, 6.0);
			float damage = PetAbilities.modifyDamage(victim, level(server), level(server).damageSources().mobAttack(wolf), 10.0F);
			victim.discard();
			return near(damage, 13.2F);
		}, "pack hunter should add 16% damage per pet nearby");
		// Thick fur (-10%) and loyalty (-25% with the owner near).
		check(server -> near(PetAbilities.modifyDamage(mob(server, ids[0]), level(server), level(server).damageSources().generic(), 10.0F), 6.75F),
				"thick fur and loyalty should cut damage to 67.5%");
		check(server -> {
			Mob wolf = mob(server, ids[0]);
			wolf.teleportTo(wolf.getX() + 20.0, wolf.getY(), wolf.getZ());
			float damage = PetAbilities.modifyDamage(wolf, level(server), level(server).damageSources().generic(), 10.0F);
			wolf.teleportTo(wolf.getX() - 20.0, wolf.getY(), wolf.getZ());
			return near(damage, 9.0F);
		}, "loyalty should only work near the owner");

		// Alpha howl: fighting gives Strength and Speed to the pets around.
		UUID target = server(server -> victim(server, EntityTypes.VINDICATOR, 0.0, 8.0).getUUID());
		server(server -> {
			mob(server, ids[0]).setTarget((LivingEntity) server.overworld().getEntity(target));
			return null;
		});
		context.waitTicks(3);
		check(server -> has(mob(server, ids[1]), MobEffects.STRENGTH) && has(mob(server, ids[2]), MobEffects.SPEED),
				"alpha howl should buff the pets around");

		// Guardian: when the owner is hurt the wolf leaps to the attacker.
		check(server -> {
			Mob wolf = mob(server, ids[0]);
			Pets.setOrder(wolf, PetOrder.STAY);
			wolf.setTarget(null);
			wolf.teleportTo(wolf.getX() + 12.0, wolf.getY(), wolf.getZ());
			LivingEntity attacker = (LivingEntity) server.overworld().getEntity(target);
			ServerPlayer player = player(server);
			player.hurtServer(level(server), level(server).damageSources().mobAttack(attacker), 1.0F);
			player.setHealth(player.getMaxHealth());
			return wolf.getTarget() == attacker && wolf.distanceTo(attacker) < 2.5F;
		}, "guardian should send the wolf to whoever hurt the owner");
		cleanup(ids, target);
	}

	// ---------------------------------------------------------------- zombie

	private void zombie() {
		UUID zombie = server(server -> {
			Mob pet = pet(server, EntityTypes.ZOMBIE, 0.0, 3.0);
			grant(pet, "horde", 1, "feast", 1, "resilient", 1);
			player(server).getFoodData().setFoodLevel(10);
			Pets.setHunger(pet, 10.0F);
			LivingEntity victim = victim(server, EntityTypes.VINDICATOR, 2.0, 4.0);
			victim.hurtServer(level(server), level(server).damageSources().mobAttack(pet), 1000.0F);
			return pet.getUUID();
		});
		check(server -> player(server).getFoodData().getFoodLevel() == 12 && Pets.getHunger(mob(server, zombie)) > 11.9F,
				"feast should feed the owner and the pet");
		UUID minion = server(server -> {
			List<Mob> minions = minions(server, EntityTypes.ZOMBIE);
			return minions.size() == 1 ? minions.getFirst().getUUID() : null;
		});
		if (minion == null) {
			throw new AssertionError("horde should raise one zombie minion");
		}
		check(server -> Pets.teamOf(mob(server, minion)) != null && Pets.teamOf(mob(server, minion)).equals(player(server).getUUID()),
				"the horde zombie should fight for the owner");
		server(server -> {
			mob(server, minion).setAttached(PetAttachments.MINION, server.overworld().getGameTime() + 5);
			return null;
		});
		context.waitTicks(10);
		check(server -> server.overworld().getEntity(minion) == null, "a minion should vanish when its time is up");

		check(server -> {
			Mob pet = mob(server, zombie);
			pet.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
			pet.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100));
			pet.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 100));
			return !has(pet, MobEffects.POISON) && !has(pet, MobEffects.SLOWNESS) && has(pet, MobEffects.STRENGTH);
		}, "resilient should block poison and slowness but not strength");
		cleanup(new UUID[]{zombie});
	}

	// ---------------------------------------------------------------- spider

	private void spider() {
		UUID[] ids = server(server -> {
			Mob pet = pet(server, EntityTypes.SPIDER, 0.0, 3.0);
			grant(pet, "ambush", 1, "web", 1, "cocoon", 1);
			return new UUID[]{pet.getUUID(), victim(server, EntityTypes.VINDICATOR, 2.0, 5.0).getUUID()};
		});
		check(server -> {
			Mob spider = mob(server, ids[0]);
			LivingEntity victim = (LivingEntity) server.overworld().getEntity(ids[1]);
			float first = PetAbilities.modifyDamage(victim, level(server), level(server).damageSources().mobAttack(spider), 4.0F);
			float second = PetAbilities.modifyDamage(victim, level(server), level(server).damageSources().mobAttack(spider), 4.0F);
			return near(first, 8.0F) && near(second, 4.0F);
		}, "ambush should double only the first hit on an enemy");

		BlockPos web = server(server -> {
			LivingEntity victim = (LivingEntity) server.overworld().getEntity(ids[1]);
			mob(server, ids[0]).doHurtTarget(level(server), victim);
			return victim.blockPosition();
		});
		check(server -> level(server).getBlockState(web).is(Blocks.COBWEB), "web should trap the victim in a cobweb");
		context.waitTicks(10);
		context.takeScreenshot("catalog_spider_web");
		context.waitTicks(SpiderKind.WEB_TICKS);
		check(server -> !level(server).getBlockState(web).is(Blocks.COBWEB), "the cobweb should go away after 4 s");

		check(server -> {
			Mob spider = mob(server, ids[0]);
			spider.setHealth(spider.getMaxHealth() * 0.25F);
			spider.hurtServer(level(server), level(server).damageSources().generic(), 1.0F);
			MobEffectInstance resistance = spider.getEffect(MobEffects.RESISTANCE);
			return resistance != null && resistance.getAmplifier() == 3 && spider.getHealth() > spider.getMaxHealth() * 0.25F;
		}, "cocoon should give Resistance IV and heal a hurt spider");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- blaze

	private void blaze() {
		UUID[] ids = server(server -> {
			Mob pet = pet(server, EntityTypes.BLAZE, 0.0, 3.0);
			grant(pet, "inferno", 1, "fire_blessing", 1, "flame_shield", 1);
			player(server).removeAllEffects();
			return new UUID[]{pet.getUUID(), victim(server, EntityTypes.VINDICATOR, 3.0, 6.0).getUUID(),
					victim(server, EntityTypes.VINDICATOR, 4.5, 6.0).getUUID()};
		});
		check(server -> {
			Mob blaze = mob(server, ids[0]);
			LivingEntity target = (LivingEntity) server.overworld().getEntity(ids[1]);
			LivingEntity near = (LivingEntity) server.overworld().getEntity(ids[2]);
			target.hurtServer(level(server), level(server).damageSources().mobProjectile(blaze, blaze), 2.0F);
			return near.isOnFire() && near.getHealth() < near.getMaxHealth();
		}, "inferno should set enemies around the target on fire");
		context.waitTicks(45);
		check(server -> has(player(server), MobEffects.FIRE_RESISTANCE), "fire blessing should give the owner fire resistance");
		check(server -> {
			Mob blaze = mob(server, ids[0]);
			LivingEntity attacker = (LivingEntity) server.overworld().getEntity(ids[2]);
			attacker.clearFire();
			float before = attacker.getHealth();
			blaze.hurtServer(level(server), level(server).damageSources().mobAttack(attacker), 1.0F);
			return attacker.isOnFire() && attacker.getHealth() < before;
		}, "flame shield should burn melee attackers");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- breeze

	private void breeze() {
		UUID[] ids = server(server -> {
			Mob pet = pet(server, EntityTypes.BREEZE, 0.0, 3.0);
			grant(pet, "cyclone", 1, "updraft", 1, "gust_guard", 1);
			return new UUID[]{pet.getUUID(), victim(server, EntityTypes.VINDICATOR, 3.0, 6.0).getUUID()};
		});
		check(server -> {
			Mob breeze = mob(server, ids[0]);
			LivingEntity victim = (LivingEntity) server.overworld().getEntity(ids[1]);
			float damage = PetAbilities.modifyDamage(victim, level(server), level(server).damageSources().mobProjectile(breeze, breeze), 4.0F);
			victim.hurtServer(level(server), level(server).damageSources().mobProjectile(breeze, breeze), 2.0F);
			// Projectiles are halved at the base: 4 * 0.5 + 3.
			return near(damage, 5.0F) && has(victim, MobEffects.LEVITATION);
		}, "cyclone should add damage and lift the target");
		check(server -> {
			ServerPlayer player = player(server);
			player.setHealth(player.getMaxHealth());
			player.hurtServer(level(server), level(server).damageSources().fall(), 5.0F);
			return player.getHealth() == player.getMaxHealth();
		}, "updraft should cancel the owner's fall damage");
		check(server -> {
			Mob breeze = mob(server, ids[0]);
			breeze.teleportTo(breeze.getX() + 30.0, breeze.getY(), breeze.getZ());
			ServerPlayer player = player(server);
			player.hurtServer(level(server), level(server).damageSources().fall(), 5.0F);
			boolean hurt = player.getHealth() < player.getMaxHealth();
			player.setHealth(player.getMaxHealth());
			breeze.teleportTo(breeze.getX() - 30.0, breeze.getY(), breeze.getZ());
			return hurt;
		}, "updraft should only work near the breeze");
		check(server -> {
			Mob breeze = mob(server, ids[0]);
			LivingEntity attacker = (LivingEntity) server.overworld().getEntity(ids[1]);
			attacker.setDeltaMovement(Vec3.ZERO);
			breeze.hurtServer(level(server), level(server).damageSources().mobAttack(attacker), 1.0F);
			return attacker.getDeltaMovement().horizontalDistance() > 0.5 && !PetCooldowns.ready(breeze, PetStat.GUST_GUARD);
		}, "gust guard should blow melee attackers away");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- witch

	private void witch() {
		UUID[] ids = server(server -> {
			Mob pet = pet(server, EntityTypes.WITCH, 0.0, 3.0);
			grant(pet, "potency", 5, "corrosion", 1, "healer", 1, "elixir", 1);
			Mob hurtAlly = pet(server, EntityTypes.ZOMBIE, 1.5, 3.0);
			hurtAlly.setHealth(hurtAlly.getMaxHealth() * 0.4F);
			return new UUID[]{pet.getUUID(), victim(server, EntityTypes.VINDICATOR, 3.0, 6.0).getUUID(), hurtAlly.getUUID()};
		});
		check(server -> {
			Mob witch = mob(server, ids[0]);
			LivingEntity victim = (LivingEntity) server.overworld().getEntity(ids[1]);
			float damage = PetAbilities.modifyDamage(victim, level(server), level(server).damageSources().indirectMagic(witch, witch), 6.0F);
			victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100), witch);
			MobEffectInstance wither = victim.getEffect(MobEffects.WITHER);
			return near(damage, 9.0F) && wither != null && wither.getAmplifier() == 1;
		}, "potency should raise magic damage and corrosion should add Wither II");
		float before = server(server -> mob(server, ids[2]).getHealth());
		context.waitTicks(25);
		check(server -> mob(server, ids[2]).getHealth() >= before + WitchKind.HEALER_AMOUNT - 0.01F, "healer should heal the hurt pet");
		check(server -> {
			Mob witch = mob(server, ids[0]);
			witch.setHealth(witch.getMaxHealth() * 0.4F);
			float health = witch.getHealth();
			witch.hurtServer(level(server), level(server).damageSources().generic(), 1.0F);
			return witch.getHealth() > health + 4.0F && has(witch, MobEffects.RESISTANCE);
		}, "elixir should heal a hurt witch and give resistance");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- bee

	private void bee() {
		BlockPos crop = server(server -> {
			BlockPos pos = player(server).blockPosition().offset(3, 0, -2);
			level(server).setBlockAndUpdate(pos.below(), Blocks.FARMLAND.defaultBlockState());
			level(server).setBlockAndUpdate(pos, Blocks.WHEAT.defaultBlockState());
			player(server).removeAllEffects();
			return pos;
		});
		UUID[] ids = server(server -> {
			Mob pet = pet(server, EntityTypes.BEE, 0.0, 3.0);
			grant(pet, "regrowth", 2, "swarm", 1, "pollinator", 1, "honey_aura", 1);
			return new UUID[]{pet.getUUID(), victim(server, EntityTypes.VINDICATOR, 1.0, 4.0).getUUID()};
		});
		check(server -> {
			Bee bee = (Bee) mob(server, ids[0]);
			bee.doHurtTarget(level(server), (LivingEntity) server.overworld().getEntity(ids[1]));
			return bee.hasStung() && minions(server, EntityTypes.BEE).size() == 2;
		}, "swarm should call two allied bees when the bee stings");
		context.waitTicks(30);
		check(server -> ((CropBlock) Blocks.WHEAT).getAge(level(server).getBlockState(crop)) > 0, "pollinator should grow the crops around the owner");
		check(server -> has(player(server), MobEffects.ABSORPTION), "honey aura should give the owner absorption");
		context.takeScreenshot("catalog_bee_swarm");
		context.waitTicks(110);
		check(server -> {
			Bee bee = (Bee) mob(server, ids[0]);
			return bee.isAlive() && !bee.hasStung();
		}, "a pet bee should survive stinging and grow its stinger back");
		cleanup(ids);
		server(server -> {
			for (Mob minion : minions(server, EntityTypes.BEE)) {
				minion.discard();
			}
			return null;
		});
	}

	// ---------------------------------------------------------------- fox

	private void fox() {
		UUID fox = server(server -> {
			player(server).getInventory().clearContent();
			Mob pet = pet(server, EntityTypes.FOX, 0.0, 3.0);
			grant(pet, "plunder", 1, "lucky_find", 1, "trickster", 1);
			return pet.getUUID();
		});
		check(server -> {
			Mob pet = mob(server, fox);
			Mob sheep = EntityTypes.SHEEP.create(level(server), EntitySpawnReason.COMMAND);
			sheep.snapTo(pet.getX() + 12.0, pet.getY(), pet.getZ() + 12.0, 0.0F, 0.0F);
			level(server).addFreshEntity(sheep);
			sheep.hurtServer(level(server), level(server).damageSources().mobAttack(pet), 1000.0F);
			int wool = 0;
			for (ItemEntity item : level(server).getEntitiesOfClass(ItemEntity.class, sheep.getBoundingBox().inflate(2.0))) {
				if (item.getItem().is(ItemTags.WOOL)) {
					wool += item.getItem().getCount();
					item.discard();
				} else {
					item.discard();
				}
			}
			return wool == 2;
		}, "plunder should double the loot of what the fox kills");
		context.waitTicks(40);
		check(server -> !PetCooldowns.ready(mob(server, fox), PetStat.LUCKY_FIND) && (player(server).getInventory().getNonEquipmentItems().stream()
				.anyMatch(stack -> !stack.isEmpty()) || !mob(server, fox).getMainHandItem().isEmpty()), "lucky find should dig up a treasure that the fox brings to the owner");
		check(server -> {
			Mob pet = mob(server, fox);
			Mob enemy = victim(server, EntityTypes.VINDICATOR, 1.0, 5.0);
			enemy.setTarget(pet);
			pet.hurtServer(level(server), level(server).damageSources().mobAttack(enemy), 1.0F);
			boolean lost = enemy.getTarget() == null;
			enemy.discard();
			return lost && has(pet, MobEffects.INVISIBILITY) && has(pet, MobEffects.SPEED);
		}, "trickster should hide the fox and make enemies lose it");
		cleanup(new UUID[]{fox});
	}

	// ---------------------------------------------------------------- allay

	private void allay() {
		UUID[] ids = server(server -> {
			player(server).getInventory().clearContent();
			Mob pet = pet(server, EntityTypes.ALLAY, 0.0, 2.0);
			grant(pet, "sharp_note", 5, "symphony", 1, "magnet", 1);
			Mob target = victim(server, EntityTypes.VINDICATOR, 0.0, 7.0);
			Mob second = victim(server, EntityTypes.VINDICATOR, 1.5, 7.0);
			Mob third = victim(server, EntityTypes.VINDICATOR, -1.5, 7.0);
			ServerPlayer player = player(server);
			ItemEntity diamond = new ItemEntity(level(server), player.getX() + 5.0, player.getY() + 0.5, player.getZ() - 3.0,
					new ItemStack(Items.DIAMOND));
			level(server).addFreshEntity(diamond);
			return new UUID[]{pet.getUUID(), target.getUUID(), second.getUUID(), third.getUUID()};
		});
		for (int i = 0; i < 8; i++) {
			server(server -> {
				mob(server, ids[0]).setTarget((LivingEntity) server.overworld().getEntity(ids[1]));
				return null;
			});
			context.waitTicks(10);
		}
		check(server -> {
			for (int i = 1; i <= 3; i++) {
				LivingEntity victim = (LivingEntity) server.overworld().getEntity(ids[i]);
				if (victim.getHealth() >= victim.getMaxHealth()) {
					return false;
				}
			}
			return true;
		}, "the allay's notes should hit its target and, with symphony, two more enemies");
		check(server -> player(server).getInventory().getNonEquipmentItems().stream()
				.filter(stack -> stack.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum() == 1, "magnet should pull items into the owner's inventory");

		check(server -> {
			Mob pet = mob(server, ids[0]);
			grant(pet, "lullaby", 1);
			pet.setTarget(null);
			Mob enemy = (Mob) server.overworld().getEntity(ids[1]);
			enemy.teleportTo(pet.getX() + 2.0, pet.getY(), pet.getZ());
			enemy.setTarget(player(server));
			return true;
		}, "setup");
		context.waitTicks(15);
		check(server -> {
			Mob enemy = (Mob) server.overworld().getEntity(ids[1]);
			MobEffectInstance slowness = enemy.getEffect(MobEffects.SLOWNESS);
			return slowness != null && slowness.getAmplifier() == 2 && enemy.getTarget() == null;
		}, "lullaby should slow enemies and make them forget the owner");
		cleanup(ids);
	}

	// ---------------------------------------------------------------- horse

	private void horse() {
		UUID[] ids = server(server -> {
			Mob pet = pet(server, EntityTypes.HORSE, 0.0, 3.0);
			grant(pet, "trample", 1, "gallop", 1, "rider_guard", 1);
			return new UUID[]{pet.getUUID(), victim(server, EntityTypes.VINDICATOR, 2.0, 5.0).getUUID()};
		});
		check(server -> player(server).startRiding(mob(server, ids[0]), true, false), "the owner should mount the horse");
		check(server -> near(PetAbilities.modifyDamage(player(server), level(server), level(server).damageSources().generic(), 10.0F), 7.0F),
				"rider guard should protect the rider");
		context.waitTicks(3);
		check(server -> {
			MobEffectInstance speed = mob(server, ids[0]).getEffect(MobEffects.SPEED);
			return speed != null && speed.getAmplifier() == 2;
		}, "gallop should give the ridden horse Speed III");
		context.takeScreenshot("catalog_horse_ride");
		check(server -> {
			Mob horse = mob(server, ids[0]);
			LivingEntity victim = (LivingEntity) server.overworld().getEntity(ids[1]);
			victim.teleportTo(horse.getX(), horse.getY(), horse.getZ());
			float before = victim.getHealth();
			horse.setDeltaMovement(0.5, 0.0, 0.0);
			HorseKind.tryTrample(horse);
			return near(victim.getHealth(), before - HorseKind.TRAMPLE_DAMAGE);
		}, "trample should hurt enemies run into at a gallop");
		server(server -> {
			player(server).stopRiding();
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

	private void cleanup(UUID[] ids, UUID... more) {
		server(server -> {
			for (UUID id : ids) {
				remove(server, id);
			}
			for (UUID id : more) {
				remove(server, id);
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

	private static boolean has(LivingEntity entity, Holder<MobEffect> effect) {
		return entity.hasEffect(effect);
	}

	private static boolean near(float value, float expected) {
		return Math.abs(value - expected) < 0.01F;
	}
}
