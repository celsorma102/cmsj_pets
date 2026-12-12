package com.cmsj.pet;

import com.cmsj.Cmsj_pets;
import com.cmsj.item.CollarTier;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.roster.PetRoster;
import com.google.gson.JsonParser;
import com.mojang.brigadier.Command;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The server's settings: {@code config/cmsj_pets.json}, written with the defaults the first time the game starts.
 * {@code /pets reload} (operators) reads it again without a restart. A file that can't be read keeps the
 * settings in use and logs why.
 */
public final class PetConfig {
	/** Upper bound of "owned" per category, so the roster packet stays bounded. */
	public static final int MAX_OWNED_PER_CATEGORY = 200;

	public record Limits(int inWorld, int owned) {
		public static final Codec<Limits> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.intRange(1, MAX_OWNED_PER_CATEGORY).fieldOf("in_world").forGetter(Limits::inWorld),
				Codec.intRange(1, MAX_OWNED_PER_CATEGORY).fieldOf("owned").forGetter(Limits::owned)
		).apply(i, Limits::new));
	}

	public record AllLimits(Limits combat, Limits sustenance, Limits mount) {
		public static final AllLimits DEFAULT = new AllLimits(new Limits(6, 20), new Limits(10, 30), new Limits(1, 10));
		public static final Codec<AllLimits> CODEC = RecordCodecBuilder.create(i -> i.group(
				Limits.CODEC.optionalFieldOf("combat", DEFAULT.combat()).forGetter(AllLimits::combat),
				Limits.CODEC.optionalFieldOf("sustenance", DEFAULT.sustenance()).forGetter(AllLimits::sustenance),
				Limits.CODEC.optionalFieldOf("mount", DEFAULT.mount()).forGetter(AllLimits::mount)
		).apply(i, AllLimits::new));

		public Limits of(PetCategory category) {
			return switch (category) {
				case COMBAT -> combat;
				case SUSTENANCE -> sustenance;
				case MOUNT -> mount;
			};
		}
	}

	/**
	 * Share of the vanilla health and damage a pet gains with every level after the first, by the collar its mob needs:
	 * stronger mobs grow faster. Level 30 with the defaults: leather 108%, iron 137%, diamond 180%, netherite 224% of
	 * the vanilla mob, before skills.
	 */
	public record LevelGrowth(float leather, float iron, float diamond, float netherite) {
		public static final LevelGrowth DEFAULT = new LevelGrowth(0.02F, 0.03F, 0.045F, 0.06F);
		public static final Codec<LevelGrowth> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.floatRange(0.0F, 1.0F).optionalFieldOf("leather", DEFAULT.leather()).forGetter(LevelGrowth::leather),
				Codec.floatRange(0.0F, 1.0F).optionalFieldOf("iron", DEFAULT.iron()).forGetter(LevelGrowth::iron),
				Codec.floatRange(0.0F, 1.0F).optionalFieldOf("diamond", DEFAULT.diamond()).forGetter(LevelGrowth::diamond),
				Codec.floatRange(0.0F, 1.0F).optionalFieldOf("netherite", DEFAULT.netherite()).forGetter(LevelGrowth::netherite)
		).apply(i, LevelGrowth::new));

		public float of(CollarTier tier) {
			return switch (tier) {
				case LEATHER -> leather;
				case IRON -> iron;
				case DIAMOND -> diamond;
				case NETHERITE -> netherite;
			};
		}
	}

	/**
	 * @param hostileCaptureHealth share of max health a hostile mob must be at (or below) to accept a collar
	 * @param assistShare          share of the kill experience a pet gets for helping
	 * @param maxLevel             level cap of every pet (a mob's profile may set a lower one)
	 * @param levelOneStrength     share of the vanilla health and damage a pet has
	 * @param reviveSeconds        crouching time to revive a downed pet
	 * @param downedSeconds        time a downed pet waits for help before it is knocked out
	 * @param knockoutMinutes      rest of a knocked out pet before it can be summoned
	 * @param productionMultiplier multiplies the time sustenance pets take to produce
	 * @param cooldownMultiplier   multiplies the cooldown of every unique ability
	 * @param pvp                  pets attack other players and their pets
	 * @param disabledMobs         mob ids that no collar captures
	 * @param minHealth            least max health of a pet (before skills), so tiny mobs don't die at a touch
	 * @param levelGrowth          share of the vanilla health and damage gained per level, by collar tier
	 */
	public record Values(AllLimits limits, float hostileCaptureHealth, float assistShare, int maxLevel, float levelOneStrength,
						 int reviveSeconds, int downedSeconds, int knockoutMinutes, float productionMultiplier, float cooldownMultiplier,
						 boolean pvp, List<String> disabledMobs, float minHealth, LevelGrowth levelGrowth) {
		public static final Values DEFAULT = new Values(AllLimits.DEFAULT, 0.5F, 0.5F, 30, 0.5F, 10, 60, 5, 1.0F, 1.0F, false, List.of(), 6.0F,
				LevelGrowth.DEFAULT);

		public static final Codec<Values> CODEC = RecordCodecBuilder.create(i -> i.group(
				AllLimits.CODEC.optionalFieldOf("limits", DEFAULT.limits()).forGetter(Values::limits),
				Codec.floatRange(0.01F, 1.0F).optionalFieldOf("hostile_capture_health", DEFAULT.hostileCaptureHealth()).forGetter(Values::hostileCaptureHealth),
				Codec.floatRange(0.0F, 1.0F).optionalFieldOf("assist_share", DEFAULT.assistShare()).forGetter(Values::assistShare),
				Codec.intRange(1, 100).optionalFieldOf("max_level", DEFAULT.maxLevel()).forGetter(Values::maxLevel),
				Codec.floatRange(0.05F, 2.0F).optionalFieldOf("level_one_strength", DEFAULT.levelOneStrength()).forGetter(Values::levelOneStrength),
				Codec.intRange(1, 600).optionalFieldOf("revive_seconds", DEFAULT.reviveSeconds()).forGetter(Values::reviveSeconds),
				Codec.intRange(1, 3600).optionalFieldOf("downed_seconds", DEFAULT.downedSeconds()).forGetter(Values::downedSeconds),
				Codec.intRange(0, 1440).optionalFieldOf("knockout_minutes", DEFAULT.knockoutMinutes()).forGetter(Values::knockoutMinutes),
				Codec.floatRange(0.05F, 20.0F).optionalFieldOf("production_multiplier", DEFAULT.productionMultiplier()).forGetter(Values::productionMultiplier),
				Codec.floatRange(0.0F, 20.0F).optionalFieldOf("cooldown_multiplier", DEFAULT.cooldownMultiplier()).forGetter(Values::cooldownMultiplier),
				Codec.BOOL.optionalFieldOf("pvp", DEFAULT.pvp()).forGetter(Values::pvp),
				Codec.STRING.listOf().optionalFieldOf("disabled_mobs", DEFAULT.disabledMobs()).forGetter(Values::disabledMobs),
				Codec.floatRange(1.0F, 100.0F).optionalFieldOf("min_health", DEFAULT.minHealth()).forGetter(Values::minHealth),
				LevelGrowth.CODEC.optionalFieldOf("level_growth", DEFAULT.levelGrowth()).forGetter(Values::levelGrowth)
		).apply(i, Values::new));
	}

	/** The file written the first time, with every setting at its default. */
	private static final String DEFAULT_FILE = """
			{
			  "limits": {
			    "combat": { "in_world": 6, "owned": 20 },
			    "sustenance": { "in_world": 10, "owned": 30 },
			    "mount": { "in_world": 1, "owned": 10 }
			  },
			  "hostile_capture_health": 0.5,
			  "assist_share": 0.5,
			  "max_level": 30,
			  "level_one_strength": 0.5,
			  "revive_seconds": 10,
			  "downed_seconds": 60,
			  "knockout_minutes": 5,
			  "production_multiplier": 1.0,
			  "cooldown_multiplier": 1.0,
			  "pvp": false,
			  "disabled_mobs": [],
			  "min_health": 6.0,
			  "level_growth": { "leather": 0.02, "iron": 0.03, "diamond": 0.045, "netherite": 0.06 }
			}
			""";

	private static volatile Values values = Values.DEFAULT;

	private PetConfig() {
	}

	public static Values get() {
		return values;
	}

	/** For tests: replaces the settings in use without touching the file. */
	public static void set(Values newValues) {
		values = newValues;
	}

	public static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(Cmsj_pets.MOD_ID + ".json");
	}

	public static void init() {
		load();
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) ->
				source.getEntity() == null || !pvpBlocked(source.getEntity(), victim));
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("pets").then(Commands.literal("reload").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
						.executes(context -> {
							String error = load();
							if (error != null) {
								context.getSource().sendFailure(Component.translatable("command.cmsj_pets.reload.failed", error));
								return 0;
							}
							applyToWorld(context.getSource().getServer());
							context.getSource().sendSuccess(() -> Component.translatable("command.cmsj_pets.reload.success"), true);
							return Command.SINGLE_SUCCESS;
						}))));
	}

	/**
	 * Reads the file, writing the defaults first if there is none.
	 *
	 * @return null when it worked, or what went wrong (the settings in use stay)
	 */
	public static String load() {
		Path path = path();
		try {
			if (Files.notExists(path)) {
				Files.createDirectories(path.getParent());
				// Written out by hand: the codec leaves out every field at its default, which would give "{}".
				Files.writeString(path, DEFAULT_FILE);
				values = Values.DEFAULT;
				return null;
			}
			DataResult<Values> result = Values.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(path)));
			if (result.error().isPresent()) {
				String message = result.error().get().message();
				Cmsj_pets.LOGGER.warn("Could not read {}: {}", path, message);
				return message;
			}
			values = result.getOrThrow();
			return null;
		} catch (IOException | RuntimeException e) {
			Cmsj_pets.LOGGER.warn("Could not read {}", path, e);
			return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
		}
	}

	/** After a reload: pets get their strength and level cap again, and players their roster with the new limits. */
	public static void applyToWorld(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			List<Mob> pets = new ArrayList<>();
			for (Entity entity : level.getAllEntities()) {
				if (entity instanceof Mob mob && Pets.isPet(mob)) {
					pets.add(mob);
				}
			}
			pets.forEach(PetLevels::refresh);
		}
		server.getPlayerList().getPlayers().forEach(player -> PetRoster.sync(player, false));
	}

	// ---------------------------------------------------------------- shortcuts

	/**
	 * With pvp off, a pet and another player (or that player's pets) leave each other alone: no targeting
	 * and no damage either way, area attacks included.
	 */
	public static boolean pvpBlocked(Entity a, Entity b) {
		if (values.pvp() || !Pets.isPet(a) && !Pets.isPet(b)) {
			return false;
		}
		UUID teamA = Pets.teamOf(a);
		UUID teamB = Pets.teamOf(b);
		return teamA != null && teamB != null && !teamA.equals(teamB);
	}

	public static boolean disabled(EntityType<?> type) {
		return values.disabledMobs().contains(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
	}

	/** A unique ability's cooldown, scaled by the setting. */
	public static int cooldown(int ticks) {
		return Math.round(ticks * values.cooldownMultiplier());
	}
}
