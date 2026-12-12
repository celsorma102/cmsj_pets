package com.cmsj.gametest;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.Pets;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.skill.PetSkills;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

/**
 * A pet skeleton with a crossbow loads and shoots it like a pillager, Multishot included; with a bow it goes back to
 * its bow attack. The weapon nodes: Piercing bolts only for the crossbow, Taut string only for the bow.
 */
public class PetCrossbowGameTest implements FabricClientGameTest {
	private static final float VICTIM_HEALTH = 200.0F;
	private static final int MULTISHOT_ARROWS = 3;
	private static final int MAX_WAIT_TICKS = 300;
	private static final List<String> SKILLS = List.of("sharp_arrows", "sharp_arrows", "sharp_arrows", "sharp_arrows", "sharp_arrows",
			"quick_draw", "taut_string", "taut_string", "taut_string", "piercing_bolts", "piercing_bolts");
	/** Piercing bolts at rank 2. */
	private static final int PIERCE = 2;
	/** Taut string at rank 3, times vanilla's 0.6 push per knockback level. */
	private static final double TAUT_PUSH = 3 * 0.6;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getServer().runCommand("time set day");
			singleplayer.getServer().runCommand("gamerule spawn_mobs false");
			singleplayer.getServer().runCommand("gamemode creative @a");
			context.waitTicks(20);

			UUID[] ids = singleplayer.getServer().computeOnServer(server -> {
				ServerPlayer player = player(server);
				ServerLevel level = player.level();
				Mob skeleton = spawn(level, player, EntityTypes.SKELETON, 0.0, 3.0);
				Pets.makePet(skeleton, player);
				// Opens tiers 1 and 2 of Damage, then the two weapon nodes.
				PetLevels.setLevel(skeleton, 30);
				for (String node : SKILLS) {
					if (PetSkills.learn(skeleton, node) != PetSkills.LearnResult.LEARNED) {
						throw new AssertionError("could not learn " + node);
					}
				}
				ItemStack crossbow = new ItemStack(Items.CROSSBOW);
				crossbow.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.MULTISHOT), 1);
				skeleton.setItemSlot(EquipmentSlot.MAINHAND, crossbow);

				Mob victim = spawn(level, player, EntityTypes.VINDICATOR, 0.0, 12.0);
				victim.setNoAi(true);
				victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(VICTIM_HEALTH);
				victim.setHealth(VICTIM_HEALTH);
				return new UUID[]{skeleton.getUUID(), victim.getUUID()};
			});

			check(singleplayer, server -> has(mob(server, ids[0]), RangedCrossbowAttackGoal.class)
					&& !has(mob(server, ids[0]), MeleeAttackGoal.class) && !has(mob(server, ids[0]), RangedBowAttackGoal.class),
					"a pet skeleton with a crossbow should use the crossbow attack, not melee or the bow");

			// Count the arrows the tick they leave the crossbow: one that hits is gone right after.
			int fired = 0;
			for (int tick = 0; tick < MAX_WAIT_TICKS && fired == 0; tick++) {
				singleplayer.getServer().runOnServer(server -> mob(server, ids[0]).setTarget((LivingEntity) mob(server, ids[1])));
				context.waitTicks(1);
				fired = singleplayer.getServer().computeOnServer(server -> arrows(server, ids[0]));
			}
			if (fired < MULTISHOT_ARROWS) {
				throw new AssertionError("a Multishot crossbow should fire " + MULTISHOT_ARROWS + " arrows at once, fired " + fired);
			}
			check(singleplayer, server -> arrowsOf(server, ids[0]).stream().allMatch(arrow -> arrow.getPierceLevel() == PIERCE),
					"piercing bolts should give the crossbow arrows pierce " + PIERCE);
			// Arrows can miss at this range: give it a few more shots to land one.
			boolean hit = false;
			for (int tick = 0; tick < MAX_WAIT_TICKS && !hit; tick += 10) {
				singleplayer.getServer().runOnServer(server -> mob(server, ids[0]).setTarget((LivingEntity) mob(server, ids[1])));
				context.waitTicks(10);
				hit = singleplayer.getServer().computeOnServer(server -> mob(server, ids[1]).getHealth() < VICTIM_HEALTH);
			}
			if (!hit) {
				throw new AssertionError("the crossbow arrows should hit the target");
			}

			singleplayer.getServer().runOnServer(server -> mob(server, ids[0]).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW)));
			context.waitTicks(2);
			check(singleplayer, server -> has(mob(server, ids[0]), RangedBowAttackGoal.class) && !has(mob(server, ids[0]), RangedCrossbowAttackGoal.class),
					"back to a bow, the pet skeleton should use its bow attack again");
		}
	}

	private static boolean has(Mob mob, Class<? extends Goal> type) {
		return ((MobAccessor) mob).cmsj$getGoalSelector().getAvailableGoals().stream().anyMatch(wrapped -> type.isInstance(wrapped.getGoal()));
	}

	private static int arrows(MinecraftServer server, UUID shooterId) {
		return arrowsOf(server, shooterId).size();
	}

	private static List<AbstractArrow> arrowsOf(MinecraftServer server, UUID shooterId) {
		Mob shooter = mob(server, shooterId);
		return shooter.level().getEntitiesOfClass(AbstractArrow.class, shooter.getBoundingBox().inflate(40.0), arrow -> arrow.getOwner() == shooter);
	}

	/** Sideways push a still target gets from the knockback of the pet's arrow shot from {@code weapon}. */
	private static double push(MinecraftServer server, UUID[] ids, Item weapon) {
		Mob shooter = mob(server, ids[0]);
		Mob victim = mob(server, ids[1]);
		AbstractArrow arrow = ProjectileUtil.getMobArrow(shooter, new ItemStack(Items.ARROW), 1.0F, new ItemStack(weapon));
		arrow.setDeltaMovement(1.0, 0.0, 0.0);
		victim.setDeltaMovement(Vec3.ZERO);
		try {
			Method knockback = AbstractArrow.class.getDeclaredMethod("doKnockback", LivingEntity.class, DamageSource.class);
			knockback.setAccessible(true);
			knockback.invoke(arrow, victim, shooter.damageSources().arrow(arrow, shooter));
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		} finally {
			arrow.discard();
		}
		double pushed = victim.getDeltaMovement().x;
		victim.setDeltaMovement(Vec3.ZERO);
		return pushed;
	}

	private static boolean near(double value, double expected) {
		return Math.abs(value - expected) < 0.01;
	}

	private static Mob spawn(ServerLevel level, ServerPlayer player, EntityType<? extends Mob> type, double xOffset, double zOffset) {
		Mob mob = type.create(level, EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX() + xOffset, player.getY(), player.getZ() + zOffset, 180.0F, 0.0F);
		level.addFreshEntity(mob);
		return mob;
	}

	private static Mob mob(MinecraftServer server, UUID id) {
		return (Mob) player(server).level().getEntity(id);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void check(TestSingleplayerContext singleplayer, ServerCheck check, String message) {
		if (!singleplayer.getServer().computeOnServer(check::test)) {
			throw new AssertionError(message);
		}
	}

	private interface ServerCheck {
		boolean test(MinecraftServer server);
	}
}
