package com.cmsj.pet;

import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.level.PetProfiles;
import com.cmsj.pet.roster.PetRoster;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.FloatArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Operator commands to try levels out:
 * <ul>
 *     <li>{@code /pets level <player> <level>}: sets the level of the pet the player looks at.</li>
 *     <li>{@code /pets xp <player> <amount>}: gives it experience, through the normal level-up rules.</li>
 * </ul>
 * The pet is the one of the player they are looking at (up to {@link #RANGE} blocks), or the mount they ride.
 */
public final class PetCommands {
	public static final double RANGE = 16.0;

	private PetCommands() {
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("pets")
						.then(Commands.literal("level").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
								.then(Commands.argument("player", EntityArgument.player())
										.then(Commands.argument("level", IntegerArgument.integer(1, 100))
												.executes(context -> level(context, IntegerArgument.getInteger(context, "level"))))))
						.then(Commands.literal("xp").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
								.then(Commands.argument("player", EntityArgument.player())
										.then(Commands.argument("amount", FloatArgument.floatArg(0.0F))
												.executes(context -> xp(context, FloatArgument.getFloat(context, "amount"))))))));
	}

	private static int level(CommandContext<CommandSourceStack> context, int requested) throws CommandSyntaxException {
		ServerPlayer player = EntityArgument.getPlayer(context, "player");
		Mob pet = target(player);
		if (pet == null) {
			context.getSource().sendFailure(Component.translatable("command.cmsj_pets.no_pet", player.getDisplayName()));
			return 0;
		}
		int level = PetLevels.changeLevel(pet, requested);
		context.getSource().sendSuccess(() -> Component.translatable("command.cmsj_pets.level.success", PetRoster.nameOf(pet), level), true);
		return level;
	}

	private static int xp(CommandContext<CommandSourceStack> context, float amount) throws CommandSyntaxException {
		ServerPlayer player = EntityArgument.getPlayer(context, "player");
		Mob pet = target(player);
		if (pet == null) {
			context.getSource().sendFailure(Component.translatable("command.cmsj_pets.no_pet", player.getDisplayName()));
			return 0;
		}
		PetData before = Pets.get(pet);
		if (before.level() >= PetProfiles.get(pet.getType()).maxLevel()) {
			context.getSource().sendFailure(Component.translatable("command.cmsj_pets.xp.maxed", PetRoster.nameOf(pet)));
			return 0;
		}
		PetLevels.addXp(pet, amount);
		PetData after = Pets.get(pet);
		context.getSource().sendSuccess(() -> Component.translatable("command.cmsj_pets.xp.success", PetRoster.nameOf(pet),
				Math.round(amount), after.level(), Math.round(after.xp())), true);
		return Command.SINGLE_SUCCESS;
	}

	/** The pet {@code player} owns and is looking at, or else the mount they ride. */
	public static @Nullable Mob target(ServerPlayer player) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0F).scale(RANGE);
		AABB area = player.getBoundingBox().expandTowards(look).inflate(1.0);
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, eye.add(look), area,
				entity -> entity instanceof Mob mob && Pets.isOwnedBy(mob, player), RANGE * RANGE);
		if (hit != null && hit.getEntity() instanceof Mob mob) {
			return mob;
		}
		return player.getVehicle() instanceof Mob mount && Pets.isOwnedBy(mount, player) ? mount : null;
	}
}
