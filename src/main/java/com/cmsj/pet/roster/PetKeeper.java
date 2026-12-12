package com.cmsj.pet.roster;

import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.Truce;
import com.cmsj.pet.bestiary.PetBestiary;
import com.cmsj.pet.kind.combat.SlimeSplit;
import com.cmsj.pet.roster.PetActionPayload.Action;
import com.cmsj.pet.skill.PetSkills;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * The actions of the pets screen: store, summon, recall, locate, release and favorite.
 * <p>
 * A pet in an unloaded chunk is searched for: its last known chunk is force-loaded for a few
 * seconds and the action runs as soon as the pet shows up.
 */
public final class PetKeeper {
	private static final int SEARCH_TICKS = 100;
	private static final int GLOW_TICKS = 200;
	private static final List<Search> SEARCHES = new ArrayList<>();

	private PetKeeper() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(PetActionPayload.TYPE, PetActionPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(RosterPayload.TYPE, RosterPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(PetActionPayload.TYPE, (payload, context) -> handle(context.player(), payload));
		ServerTickEvents.END_SERVER_TICK.register(PetKeeper::tickSearches);
		// Never leave a chunk force-loaded in the save.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			SEARCHES.forEach(Search::release);
			SEARCHES.clear();
		});
	}

	/** Sends the roster and opens the pets screen. */
	public static void open(ServerPlayer player) {
		PetRoster.sync(player, true);
	}

	private static void handle(ServerPlayer player, PetActionPayload payload) {
		Action action = payload.action();
		if (player.isSpectator() && action != Action.OPEN && action != Action.REFRESH) {
			return;
		}
		UUID id = payload.pet();
		switch (action) {
			case OPEN, REFRESH -> {
			}
			case STORE -> store(player, id);
			case SUMMON -> summon(player, id);
			case RECALL -> recall(player, id);
			case LOCATE -> locate(player, id);
			case RELEASE -> release(player, id);
			case FAVORITE -> PetRoster.find(player, id).ifPresent(r -> PetRoster.put(player, r.withFavorite(!r.favorite())));
			case TOGGLE_ORDER -> toggleOrder(player, id);
			case STORE_ALL -> activeIds(player, PetActionPayload.categoryOf(id)).forEach(petId -> store(player, petId));
			case RECALL_ALL -> activeIds(player, PetActionPayload.categoryOf(id)).forEach(petId -> recall(player, petId));
			case BESTIARY -> {
				PetBestiary.send(player);
				return;
			}
		}
		PetRoster.sync(player, action == Action.OPEN);
	}

	/** Active pets, of one category or (null) of all. */
	private static List<UUID> activeIds(ServerPlayer player, @Nullable PetCategory category) {
		return PetRoster.get(player).stream()
				.filter(r -> !r.stored() && (category == null || PetCategory.of(r.type()) == category))
				.map(PetRecord::id).toList();
	}

	private static void toggleOrder(ServerPlayer player, UUID id) {
		if (PetRoster.find(player, id).isEmpty()) {
			return;
		}
		Mob pet = PetRoster.findLoaded(server(player), id);
		if (pet != null) {
			PetOrder order = Pets.getOrder(pet).next();
			Pets.setOrder(pet, order);
			player.sendOverlayMessage(Component.translatable("message.cmsj_pets.roster.order." + order.getSerializedName(), PetRoster.nameOf(pet)));
		}
	}

	// ---------------------------------------------------------------- store

	public static void store(ServerPlayer player, UUID id) {
		PetRecord record = PetRoster.find(player, id).orElse(null);
		if (record == null || record.stored()) {
			return;
		}
		Mob pet = PetRoster.findLoaded(server(player), id);
		if (pet != null) {
			storeNow(player, pet, record);
		} else {
			search(player, record, Action.STORE);
		}
	}

	/** Saves the pet with everything it carries into the roster and removes it from the world. */
	public static void storeNow(ServerPlayer player, Mob pet, PetRecord record) {
		if (downed(player, pet)) {
			return;
		}
		pet.ejectPassengers();
		pet.stopRiding();
		if (pet.isLeashed()) {
			pet.dropLeash();
		}
		pet.setTarget(null);

		TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, pet.registryAccess());
		pet.saveWithoutId(output);
		CompoundTag data = output.buildResult();
		ServerLevel level = (ServerLevel) pet.level();
		// The record is stored before the entity goes away, so the unload event sees it as stored.
		PetRoster.put(player, PetRoster.withLive(record, pet).asStored(data, level.getServer().overworld().getGameTime()));

		poof(level, pet);
		level.playSound(null, pet.blockPosition(), SoundEvents.BUNDLE_INSERT, SoundSource.NEUTRAL, 1.0F, 0.8F);
		pet.discard();
		player.sendOverlayMessage(Component.translatable("message.cmsj_pets.roster.stored", record.name()));
	}

	// ---------------------------------------------------------------- summon

	public static void summon(ServerPlayer player, UUID id) {
		PetRecord record = PetRoster.find(player, id).orElse(null);
		if (record == null || !record.stored()) {
			return;
		}
		long now = server(player).overworld().getGameTime();
		if (record.recoverAt() > now) {
			int seconds = (int) ((record.recoverAt() - now + 19) / 20);
			player.sendOverlayMessage(Component.translatable("message.cmsj_pets.roster.recovering", record.name(),
					String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)));
			return;
		}
		PetCategory category = PetCategory.of(record.type());
		if (category.maxActive() == 1) {
			// One mount at a time: the one in the world goes back to storage.
			for (UUID active : activeIds(player, category)) {
				store(player, active);
			}
		}
		if (PetRoster.activeCount(player, category) >= category.maxActive()) {
			player.sendOverlayMessage(Component.translatable("message.cmsj_pets.roster.active_limit." + category.getSerializedName(),
					category.maxActive()));
			return;
		}
		ServerLevel level = player.level();
		Optional<CompoundTag> data = record.data();
		Entity created = data.isEmpty() ? null : EntityType.create(record.type(),
				TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), data.get()), level, EntitySpawnReason.LOAD).orElse(null);
		if (!(created instanceof Mob pet) || PetRoster.findLoaded(server(player), id) != null) {
			player.sendOverlayMessage(Component.translatable("message.cmsj_pets.roster.summon_failed", record.name()));
			return;
		}

		pet.setDeltaMovement(Vec3.ZERO);
		pet.resetFallDistance();
		pet.clearFire();
		pet.setHealth(PetRoster.restedHealth(record, level.getServer().overworld().getGameTime()));
		placeNear(pet, player);
		Pets.setOrder(pet, PetOrder.FOLLOW);

		PetRoster.put(player, PetRoster.withLive(record.asActive(), pet));
		if (!level.addFreshEntity(pet)) {
			PetRoster.put(player, record);
			player.sendOverlayMessage(Component.translatable("message.cmsj_pets.roster.summon_failed", record.name()));
			return;
		}
		poof(level, pet);
		level.playSound(null, pet.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.5F, 1.2F);
		player.sendOverlayMessage(Component.translatable("message.cmsj_pets.roster.summoned", record.name()));
	}

	// ---------------------------------------------------------------- recall

	public static void recall(ServerPlayer player, UUID id) {
		PetRecord record = PetRoster.find(player, id).orElse(null);
		if (record == null) {
			return;
		}
		if (record.stored()) {
			summon(player, id);
			return;
		}
		Mob pet = PetRoster.findLoaded(server(player), id);
		if (pet != null) {
			recallNow(player, pet);
		} else {
			search(player, record, Action.RECALL);
		}
	}

	/** Pets closer than this are moved; farther ones (or in another dimension) are stored and summoned again. */
	private static final double RECALL_MOVE_DISTANCE = 64.0;

	/**
	 * Brings a loaded pet next to its owner. A pet far away or in another dimension is stored and summoned
	 * again instead of moved, so it never has to cross unloaded chunks.
	 */
	public static void recallNow(ServerPlayer player, Mob pet) {
		if (downed(player, pet)) {
			return;
		}
		if (pet.level() != player.level() || pet.distanceToSqr(player) > RECALL_MOVE_DISTANCE * RECALL_MOVE_DISTANCE) {
			PetRecord record = PetRoster.find(player, pet.getUUID()).orElse(null);
			if (record != null) {
				storeNow(player, pet, record);
				summon(player, pet.getUUID());
				player.sendOverlayMessage(Component.translatable("message.cmsj_pets.roster.recalled", record.name()));
			}
			return;
		}

		pet.stopRiding();
		if (pet.isLeashed()) {
			pet.dropLeash();
		}
		pet.setTarget(null);
		pet.getNavigation().stop();
		poof((ServerLevel) pet.level(), pet);
		placeNear(pet, player);
		pet.resetFallDistance();
		Pets.setOrder(pet, PetOrder.FOLLOW);
		poof(player.level(), pet);
		player.level().playSound(null, pet.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 0.6F, 1.4F);
		player.sendOverlayMessage(Component.translatable("message.cmsj_pets.roster.recalled", PetRoster.nameOf(pet)));
	}

	// ---------------------------------------------------------------- locate

	public static void locate(ServerPlayer player, UUID id) {
		PetRecord record = PetRoster.find(player, id).orElse(null);
		if (record == null) {
			return;
		}
		if (record.stored()) {
			player.sendSystemMessage(Component.translatable("message.cmsj_pets.roster.locate_stored", record.name()));
			return;
		}
		Mob pet = PetRoster.findLoaded(server(player), id);
		if (pet != null) {
			pet.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_TICKS, 0, false, false));
			BlockPos pos = pet.blockPosition();
			if (pet.level() == player.level()) {
				int distance = (int) Math.sqrt(player.distanceToSqr(pet));
				player.sendSystemMessage(Component.translatable("message.cmsj_pets.roster.locate",
						PetRoster.nameOf(pet), pos.getX(), pos.getY(), pos.getZ(), distance));
			} else {
				player.sendSystemMessage(Component.translatable("message.cmsj_pets.roster.locate_dimension",
						PetRoster.nameOf(pet), pos.getX(), pos.getY(), pos.getZ(), pet.level().dimension().identifier().toString()));
			}
			return;
		}
		if (record.lastPos().isPresent()) {
			BlockPos pos = record.lastPos().get().pos();
			player.sendSystemMessage(Component.translatable("message.cmsj_pets.roster.locate_far",
					record.name(), pos.getX(), pos.getY(), pos.getZ()));
		} else {
			player.sendSystemMessage(Component.translatable("message.cmsj_pets.roster.not_found", record.name()));
		}
	}

	// ---------------------------------------------------------------- release

	public static void release(ServerPlayer player, UUID id) {
		PetRecord record = PetRoster.find(player, id).orElse(null);
		if (record == null) {
			return;
		}
		if (record.stored()) {
			PetRoster.remove(player, id);
			player.sendOverlayMessage(Component.translatable("message.cmsj_pets.roster.released", record.name()));
			return;
		}
		Mob pet = PetRoster.findLoaded(server(player), id);
		if (pet != null) {
			releaseNow(player, pet);
		} else {
			search(player, record, Action.RELEASE);
		}
	}

	/**
	 * Gives a pet back to the wild. The mob is rebuilt from its own save data without the pet marker,
	 * so it gets all its vanilla goals back (including the ones the pet goals replaced).
	 */
	public static void releaseNow(ServerPlayer player, Mob pet) {
		if (downed(player, pet)) {
			return;
		}
		Component name = PetRoster.nameOf(pet);
		PetRoster.remove(player, pet.getUUID());
		pet.removeAttached(PetAttachments.PET);
		PetSkills.strip(pet);
		if (pet.getCustomName() != null && pet.getCustomName().getContents() instanceof TranslatableContents contents
				&& contents.getKey().equals(pet.getType().getDescriptionId())) {
			pet.setCustomName(null);
		}
		pet.setCustomNameVisible(false);
		pet.setTarget(null);

		TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, pet.registryAccess());
		pet.saveWithoutId(output);
		CompoundTag data = output.buildResult();
		data.remove(Entity.TAG_UUID);
		data.putBoolean("PersistenceRequired", false);

		ServerLevel level = (ServerLevel) pet.level();
		EntityType<?> type = pet.getType();
		BlockPos at = pet.blockPosition();
		poof(level, pet);
		pet.discard();
		EntityType.create(type, TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), data), level, EntitySpawnReason.LOAD)
				.ifPresent(entity -> {
					if (entity instanceof Mob mob) {
						Truce.start(mob, player.getUUID());
					}
					level.addFreshEntity(entity);
				});
		level.playSound(null, at, SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 1.0F, 0.5F);
		player.sendOverlayMessage(Component.translatable("message.cmsj_pets.roster.released", name));
	}

	// ---------------------------------------------------------------- searching unloaded pets

	private static void search(ServerPlayer player, PetRecord record, Action action) {
		MinecraftServer server = server(player);
		GlobalPos pos = record.lastPos().orElse(null);
		ServerLevel level = pos == null ? null : server.getLevel(pos.dimension());
		if (level == null) {
			player.sendOverlayMessage(Component.translatable("message.cmsj_pets.roster.not_found", record.name()));
			return;
		}
		for (Search search : SEARCHES) {
			if (search.pet.equals(record.id())) {
				search.action = action;
				return;
			}
		}
		ChunkPos chunk = ChunkPos.containing(pos.pos());
		boolean forced = level.setChunkForced(chunk.x(), chunk.z(), true);
		SEARCHES.add(new Search(player.getUUID(), record.id(), action, level, chunk, forced));
		player.sendOverlayMessage(Component.translatable("message.cmsj_pets.roster.searching", record.name()));
	}

	private static void tickSearches(MinecraftServer server) {
		if (SEARCHES.isEmpty()) {
			return;
		}
		Iterator<Search> iterator = SEARCHES.iterator();
		List<ServerPlayer> toSync = new ArrayList<>();
		while (iterator.hasNext()) {
			Search search = iterator.next();
			Mob pet = PetRoster.findLoaded(server, search.pet);
			if (pet == null && --search.ticksLeft > 0) {
				continue;
			}
			iterator.remove();
			search.release();
			ServerPlayer owner = server.getPlayerList().getPlayer(search.owner);
			if (owner == null) {
				continue;
			}
			PetRecord record = PetRoster.find(owner, search.pet).orElse(null);
			if (record == null || record.stored()) {
				continue;
			}
			if (pet == null) {
				owner.sendOverlayMessage(Component.translatable("message.cmsj_pets.roster.not_found", record.name()));
			} else {
				switch (search.action) {
					case STORE -> storeNow(owner, pet, record);
					case RECALL -> recallNow(owner, pet);
					case RELEASE -> releaseNow(owner, pet);
					default -> {
					}
				}
			}
			if (!toSync.contains(owner)) {
				toSync.add(owner);
			}
		}
		toSync.forEach(player -> PetRoster.sync(player, false));
	}

	private static final class Search {
		final UUID owner;
		final UUID pet;
		final ServerLevel level;
		final ChunkPos chunk;
		final boolean forced;
		Action action;
		int ticksLeft = SEARCH_TICKS;

		Search(UUID owner, UUID pet, Action action, ServerLevel level, ChunkPos chunk, boolean forced) {
			this.owner = owner;
			this.pet = pet;
			this.action = action;
			this.level = level;
			this.chunk = chunk;
			this.forced = forced;
		}

		/** Un-forces the chunk, only if this search was the one that forced it. */
		void release() {
			if (forced) {
				level.setChunkForced(chunk.x(), chunk.z(), false);
			}
		}
	}

	// ---------------------------------------------------------------- helpers

	/**
	 * A downed pet can't be stored, recalled or released: it has to be revived first (or wait to be knocked out).
	 * Neither can a split slime, until it joins again.
	 */
	private static boolean downed(ServerPlayer player, Mob pet) {
		if (PetDowned.isDowned(pet)) {
			player.sendOverlayMessage(Component.translatable("message.cmsj_pets.roster.downed", PetRoster.nameOf(pet)));
			return true;
		}
		if (SlimeSplit.isSplit(pet)) {
			player.sendOverlayMessage(Component.translatable("message.cmsj_pets.roster.split", PetRoster.nameOf(pet)));
			return true;
		}
		return false;
	}

	private static MinecraftServer server(ServerPlayer player) {
		return player.level().getServer();
	}

	/** Puts the mob on a free walkable block around the player, or on the player's own spot. */
	private static void placeNear(Mob mob, ServerPlayer player) {
		mob.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
		BlockPos base = player.blockPosition();
		for (int attempt = 0; attempt < 20; attempt++) {
			int dx = mob.getRandom().nextIntBetweenInclusive(-2, 2);
			int dz = mob.getRandom().nextIntBetweenInclusive(-2, 2);
			if (dx == 0 && dz == 0) {
				continue;
			}
			BlockPos pos = base.offset(dx, mob.getRandom().nextIntBetweenInclusive(-1, 1), dz);
			if (canStandAt(mob, pos)) {
				mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot() + 180.0F, 0.0F);
				mob.setYHeadRot(mob.getYRot());
				return;
			}
		}
	}

	private static boolean canStandAt(Mob mob, BlockPos pos) {
		return WalkNodeEvaluator.getPathTypeStatic(mob, pos) == PathType.WALKABLE
				&& mob.level().noCollision(mob, mob.getType().getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5));
	}

	private static void poof(ServerLevel level, @Nullable Mob mob) {
		if (mob != null) {
			level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY(0.5), mob.getZ(), 12,
					mob.getBbWidth() / 2.0, mob.getBbHeight() / 3.0, mob.getBbWidth() / 2.0, 0.02);
		}
	}
}
