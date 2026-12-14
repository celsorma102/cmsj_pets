package com.cmsj.gametest;

import java.util.Map;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import com.cmsj.pet.skill.PetAbilities;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.Pets;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** Pets with TACZ guns. Does nothing without TACZ: run with -Ptacz. */
public class PetTaczGameTest implements FabricClientGameTest {
	private static final Identifier GUN = Identifier.fromNamespaceAndPath("tacz", "glock_17");
	private static final Identifier AMMO = Identifier.fromNamespaceAndPath("tacz", "9mm");
	private TestSingleplayerContext world;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!FabricLoader.getInstance().isModLoaded("tacz")) {
			return;
		}
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			this.world = singleplayer;
			singleplayer.getServer().runCommand("gamemode creative @a");
			singleplayer.getServer().runCommand("gamerule spawn_mobs false");
			context.waitTicks(20);

			// A pet skeleton with an empty gun and no ammunition: it reloads for free and shoots.
			UUID[] free = duel(EntityTypes.SKELETON, 0, ItemStack.EMPTY, -8.0);
			context.waitTicks(200);
			check(health(free[1]) < 1000.0F, "a pet skeleton should shoot without ammunition, target health " + health(free[1]));
			look(context, "skeleton");
			context.takeScreenshot("tacz_skeleton");
			discard(free);

			// A pet zombie with an empty gun and no ammunition cannot shoot.
			UUID[] dry = duel(EntityTypes.ZOMBIE, 0, ItemStack.EMPTY, 8.0);
			context.waitTicks(100);
			check(ammoInGun(dry[0]) == 0, "a pet zombie without ammunition should not reload");
			discard(dry);

			// With ammunition in the off hand it reloads from it and shoots.
			UUID[] armed = duel(EntityTypes.ZOMBIE, 0, AmmoItemBuilder.create().setId(AMMO).setCount(60).build(), 8.0);
			context.waitTicks(200);
			int left = server(server -> mob(server, armed[0]).getOffhandItem().getCount());
			check(health(armed[1]) < 1000.0F && left < 60, "a pet zombie should shoot with its own ammunition, target health "
					+ health(armed[1]) + ", rounds left " + left);
			look(context, "zombie");
			context.takeScreenshot("tacz_zombie");
			discard(armed);

			// The arrows' own effects travel with the bullets.
			UUID[] stray = duel(EntityTypes.STRAY, 17, ItemStack.EMPTY, -8.0);
			UUID[] bogged = duel(EntityTypes.BOGGED, EntityTypes.PIG, 17, ItemStack.EMPTY, 8.0);
			context.waitTicks(60);
			check(server(server -> mob(server, stray[1]).hasEffect(MobEffects.SLOWNESS)), "a stray's bullets should slow");
			check(server(server -> mob(server, bogged[1]).hasEffect(MobEffects.POISON)), "a bogged's bullets should poison");
			discard(stray);
			discard(bogged);

			// Every type of gun is fired, each its own way. Launchers cost even a skeleton its ammunition.
			for (String gun : new String[]{"hk_mp5a5", "ak47", "sks_tactical", "ai_awp", "db_long", "m249"}) {
				check(damageWith(context, gun, 5) > 0.0F, "a pet skeleton should hit with " + gun);
			}
			check(damageWith(context, "rpg7", 0) == 0.0F, "a pet skeleton should not get free rockets");
			check(damageWith(context, "rpg7", 1) > 0.0F, "a pet skeleton should fire a loaded rocket launcher");

			// Piercing bolts: the bullet goes on to the husk behind.
			float without = behindDamage(context, 0, -8.0);
			float with = behindDamage(context, 2, 8.0);
			System.out.println("PIERCE behind: without " + without + ", with " + with);
			check(with > without, "Piercing bolts should reach the husk behind, without " + without + ", with " + with);

			// Sharp arrows, on a bullet, is a percentage.
			float[] dealt = server(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				Mob pet = spawn(player, EntityTypes.SKELETON, 0.0, -4.0);
				Pets.makePet(pet, player);
				Mob target = spawn(player, EntityTypes.HUSK, 0.0, -8.0);
				DamageSource source = new DamageSource(player.level().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
						.getOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath("tacz", "bullet"))), pet);
				float plain = PetAbilities.modifyDamage(target, player.level(), source, 10.0F);
				pet.setAttached(PetAttachments.PET, Pets.get(pet).withSkills(Map.of("sharp_arrows", 5)));
				float sharp = PetAbilities.modifyDamage(target, player.level(), source, 10.0F);
				pet.discard();
				target.discard();
				return new float[]{plain, sharp};
			});
			check(dealt[0] < 10.0F && Math.abs(dealt[1] / dealt[0] - 1.25F) < 0.01F, "Sharp arrows 5 should add 25% to a bullet, "
					+ dealt[0] + " -> " + dealt[1]);
		}
	}

	/** Damage a husk takes from a pet skeleton holding this gun with so many rounds in it. */
	private float damageWith(ClientGameTestContext context, String id, int loaded) {
		UUID[] pair = duel(EntityTypes.SKELETON, 0, ItemStack.EMPTY, -8.0);
		server(server -> {
			mob(server, pair[0]).setItemSlot(EquipmentSlot.MAINHAND, GunItemBuilder.create()
					.setId(Identifier.fromNamespaceAndPath("tacz", id)).setAmmoCount(loaded).setFireMode(FireMode.SEMI).build());
			return 0;
		});
		context.waitTicks(140);
		float taken = 1000.0F - health(pair[1]);
		System.out.println("GUN " + id + " loaded " + loaded + ": " + taken);
		discard(pair);
		return taken;
	}

	/** Damage taken by a husk standing behind the target of a pet skeleton with this rank of Piercing bolts. */
	private float behindDamage(ClientGameTestContext context, int rank, double x) {
		UUID[] piercer = duel(EntityTypes.SKELETON, 17, ItemStack.EMPTY, x);
		UUID behind = server(server -> {
			Mob pet = mob(server, piercer[0]);
			pet.setAttached(PetAttachments.PET, Pets.get(pet).withSkills(Map.of("piercing_bolts", rank)));
			Mob husk = spawn(server.getPlayerList().getPlayers().getFirst(), EntityTypes.HUSK, x, 14.0);
			husk.setNoAi(true);
			husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
			husk.setHealth(1000.0F);
			return husk.getUUID();
		});
		context.waitTicks(60);
		float taken = 1000.0F - health(behind);
		discard(new UUID[]{piercer[0], piercer[1], behind});
		return taken;
	}

	/** Brings the camera next to the pet, to see how it holds the gun. */
	private void look(ClientGameTestContext context, String type) {
		world.getServer().runCommand("execute at @e[type=minecraft:" + type + ",limit=1] run tp @a ~-2.2 ~ ~1.4 facing ~ ~-0.5 ~0.2");
		context.runOnClient(client -> {
			if (!client.gui.hud.isHidden()) {
				client.gui.hud.toggle();
			}
		});
		context.waitTicks(15);
	}

	/** A pet holding the gun and, eight blocks from it, a tough husk that does nothing. */
	private UUID[] duel(EntityType<? extends Mob> type, int loaded, ItemStack offhand, double x) {
		return duel(type, EntityTypes.HUSK, loaded, offhand, x);
	}

	private UUID[] duel(EntityType<? extends Mob> type, EntityType<? extends Mob> targetType, int loaded, ItemStack offhand, double x) {
		return server(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
			Mob pet = spawn(player, type, x, 4.0);
			Pets.makePet(pet, player);
			pet.setItemSlot(EquipmentSlot.MAINHAND, GunItemBuilder.create().setId(GUN).setAmmoCount(loaded).setFireMode(FireMode.SEMI).build());
			pet.setItemSlot(EquipmentSlot.OFFHAND, offhand.copy());
			Mob target = spawn(player, targetType, x, 12.0);
			target.setNoAi(true);
			target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
			target.setHealth(1000.0F);
			pet.setTarget(target);
			return new UUID[]{pet.getUUID(), target.getUUID()};
		});
	}

	private static Mob spawn(ServerPlayer player, EntityType<? extends Mob> type, double dx, double dz) {
		Mob mob = type.create(player.level(), EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX() + dx, player.getY(), player.getZ() + dz, 0.0F, 0.0F);
		player.level().addFreshEntity(mob);
		return mob;
	}

	private float health(UUID id) {
		return server(server -> mob(server, id).getHealth());
	}

	private int ammoInGun(UUID id) {
		return server(server -> {
			ItemStack gun = mob(server, id).getMainHandItem();
			return IGun.getIGunOrNull(gun).getCurrentAmmoCount(gun);
		});
	}

	private void discard(UUID[] ids) {
		server(server -> {
			for (UUID id : ids) {
				Mob mob = mob(server, id);
				if (mob != null) {
					mob.discard();
				}
			}
			return 0;
		});
	}

	private static Mob mob(MinecraftServer server, UUID id) {
		return (Mob) server.overworld().getEntity(id);
	}

	private <T> T server(java.util.function.Function<MinecraftServer, T> action) {
		return world.getServer().computeOnServer(action::apply);
	}

	private static void check(boolean passed, String message) {
		if (!passed) {
			throw new AssertionError(message);
		}
	}
}
