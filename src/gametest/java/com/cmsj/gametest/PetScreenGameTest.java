package com.cmsj.gametest;

import com.cmsj.client.screen.PetIconButton;
import com.cmsj.client.screen.PetScreen;
import com.cmsj.menu.PetMenus;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.PetStance;
import com.cmsj.pet.Pets;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.List;

/** Opens the pet screen for a skeleton and a creeper and takes screenshots of it. */
public class PetScreenGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getServer().runCommand("time set day");
			singleplayer.getServer().runCommand("gamerule spawn_mobs false");
			context.waitTicks(20);

			openPetScreen(singleplayer, EntityTypes.SKELETON, true, -1.0);
			context.waitForScreen(PetScreen.class);
			context.waitTicks(10);
			context.takeScreenshot("pet_screen_skeleton");

			// Rename through the text box: Tab focuses it, select all, type, Enter sends.
			context.getInput().pressKey(InputConstants.KEY_TAB);
			context.getInput().holdControl();
			context.getInput().pressKey(InputConstants.KEY_A);
			context.getInput().releaseControl();
			context.getInput().typeChars("Ossinho");
			context.getInput().pressKey(InputConstants.KEY_RETURN);
			singleplayer.getConnection().waitForServerboundPackets();
			context.waitTicks(5);
			String name = singleplayer.getServer().computeOnServer(server -> nearbyPets(server).stream()
					.filter(pet -> pet.getType() == EntityTypes.SKELETON).findFirst().orElseThrow().getCustomName().getString());
			if (!name.equals("Ossinho")) {
				throw new AssertionError("Expected the skeleton to be renamed to Ossinho but it is " + name);
			}

			pressIconButton(context, "container.cmsj_pets.pet.stance.aggressive");
			context.waitTicks(10);
			context.takeScreenshot("pet_screen_skeleton_aggressive");
			boolean aggressive = singleplayer.getServer().computeOnServer(server -> nearbyPets(server).stream()
					.allMatch(pet -> Pets.getStance(pet) == PetStance.AGGRESSIVE));
			if (!aggressive) {
				throw new AssertionError("Stance button did not change the pet's stance");
			}

			context.setScreen(() -> null);
			context.waitTicks(5);

			openPetScreen(singleplayer, EntityTypes.CREEPER, false, 1.0);
			context.waitForScreen(PetScreen.class);
			context.waitTicks(10);
			context.takeScreenshot("pet_screen_creeper");

			// Default name = the mob's own name, always shown above the head.
			boolean namesShown = singleplayer.getServer().computeOnServer(server -> nearbyPets(server).stream()
					.allMatch(pet -> pet.isCustomNameVisible() && pet.getCustomName() != null));
			if (!namesShown) {
				throw new AssertionError("Every pet should have a visible name");
			}
			context.setScreen(() -> null);
			context.getInput().lookAt(0.0F, 20.0F);
			context.waitTicks(20);
			context.takeScreenshot("pets_name_tags");
		}
	}

	/** The pet screen uses its own icon buttons, which clickScreenButton (vanilla Button only) does not find. */
	private static void pressIconButton(ClientGameTestContext context, String translationKey) {
		context.runOnClient(minecraft -> {
			PetIconButton button = minecraft.gui.screen().children().stream()
					.filter(child -> child instanceof PetIconButton b
							&& b.getMessage().getContents() instanceof TranslatableContents t && t.getKey().equals(translationKey))
					.map(PetIconButton.class::cast)
					.findFirst()
					.orElseThrow(() -> new AssertionError("No icon button " + translationKey));
			button.onPress(null);
		});
	}

	private static List<Mob> nearbyPets(MinecraftServer server) {
		ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
		return player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(8), Pets::isPet);
	}

	private static void openPetScreen(TestSingleplayerContext singleplayer, EntityType<? extends Mob> type, boolean equip, double xOffset) {
		singleplayer.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
			ServerLevel level = player.level();
			Mob mob = type.create(level, EntitySpawnReason.COMMAND);
			if (mob == null) {
				throw new AssertionError("Could not create " + type);
			}
			mob.snapTo(player.getX() + xOffset, player.getY(), player.getZ() + 3.0, 180.0F, 0.0F);
			level.addFreshEntity(mob);
			Pets.makePet(mob, player);
			Pets.setOrder(mob, PetOrder.STAY);
			mob.setHealth(mob.getMaxHealth() * 0.7F);
			Pets.setHunger(mob, 13.0F);
			if (equip) {
				mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
				mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
			}
			PetMenus.open(player, mob);
		});
	}
}
