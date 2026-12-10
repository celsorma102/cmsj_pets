package com.cmsj.gametest;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.pet.Pets;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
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
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.UUID;

/**
 * A wither skeleton pet has equipment slots now: given a bow it switches to the bow attack and, as vanilla wither
 * skeletons do, fires flaming arrows that set the target alight.
 */
public class PetWitherBowGameTest implements FabricClientGameTest {
	private static final float VICTIM_HEALTH = 200.0F;
	private static final int MAX_WAIT_TICKS = 300;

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
				Mob skeleton = spawn(level, player, EntityTypes.WITHER_SKELETON, 0.0, 3.0);
				Pets.makePet(skeleton, player);
				if (!Pets.hasEquipment(skeleton)) {
					throw new AssertionError("a wither skeleton pet should have equipment slots");
				}
				skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
				Mob victim = spawn(level, player, EntityTypes.VINDICATOR, 0.0, 12.0);
				victim.setNoAi(true);
				victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(VICTIM_HEALTH);
				victim.setHealth(VICTIM_HEALTH);
				return new UUID[]{skeleton.getUUID(), victim.getUUID()};
			});
			context.waitTicks(2);

			boolean bowGoal = singleplayer.getServer().computeOnServer(server -> ((MobAccessor) mob(server, ids[0])).cmsj$getGoalSelector()
					.getAvailableGoals().stream().anyMatch(wrapped -> wrapped.getGoal() instanceof RangedBowAttackGoal));
			if (!bowGoal) {
				throw new AssertionError("a wither skeleton pet with a bow should use the bow attack");
			}

			// Look at each arrow the tick it leaves the bow: one that hits is gone right after.
			boolean flaming = false;
			boolean fired = false;
			for (int tick = 0; tick < MAX_WAIT_TICKS && !fired; tick++) {
				singleplayer.getServer().runOnServer(server -> mob(server, ids[0]).setTarget((LivingEntity) mob(server, ids[1])));
				context.waitTicks(1);
				List<Boolean> arrows = singleplayer.getServer().computeOnServer(server -> arrowsOf(server, ids[0]).stream().map(AbstractArrow::isOnFire).toList());
				fired = !arrows.isEmpty();
				flaming = fired && arrows.stream().allMatch(onFire -> onFire);
			}
			if (!fired) {
				throw new AssertionError("a wither skeleton pet with a bow should shoot");
			}
			if (!flaming) {
				throw new AssertionError("a wither skeleton pet's arrows should be on fire");
			}

			// Arrows can miss at this range: give it a few more shots to land one.
			boolean burning = false;
			for (int tick = 0; tick < MAX_WAIT_TICKS && !burning; tick += 5) {
				singleplayer.getServer().runOnServer(server -> mob(server, ids[0]).setTarget((LivingEntity) mob(server, ids[1])));
				context.waitTicks(5);
				burning = singleplayer.getServer().computeOnServer(server -> mob(server, ids[1]).isOnFire());
			}
			if (!burning) {
				throw new AssertionError("a flaming arrow should set the target alight");
			}
		}
	}

	private static List<AbstractArrow> arrowsOf(MinecraftServer server, UUID shooterId) {
		Mob shooter = mob(server, shooterId);
		return shooter.level().getEntitiesOfClass(AbstractArrow.class, shooter.getBoundingBox().inflate(40.0), arrow -> arrow.getOwner() == shooter);
	}

	private static Mob spawn(ServerLevel level, ServerPlayer player, EntityType<? extends Mob> type, double xOffset, double zOffset) {
		Mob mob = type.create(level, EntitySpawnReason.COMMAND);
		mob.snapTo(player.getX() + xOffset, player.getY(), player.getZ() + zOffset, 0.0F, 0.0F);
		level.addFreshEntity(mob);
		return mob;
	}

	private static Mob mob(MinecraftServer server, UUID id) {
		return (Mob) player(server).level().getEntity(id);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
