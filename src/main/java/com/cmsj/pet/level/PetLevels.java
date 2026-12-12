package com.cmsj.pet.level;

import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.PetConfig;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetPassives;
import com.cmsj.pet.roster.PetRoster;
import com.cmsj.pet.skill.PetSkills;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Pet experience and levels.
 * <ul>
 *     <li>Damage dealt by a pet gives it experience.</li>
 *     <li>The pet that lands the last hit gets the full kill experience.</li>
 *     <li>Assist: pets that hurt the victim in the last {@link #ASSIST_WINDOW} ticks get a share of the kill
 *     experience (half by default) when the last hit comes from a player or another pet.</li>
 *     <li>Mounts: {@link #MOUNT_TRAVEL_XP} per {@link #MOUNT_TRAVEL_BLOCKS} blocks travelled with their owner in the
 *     saddle, and {@link #MOUNT_KILL_SHARE} of the kill experience when the owner kills something from the saddle.</li>
 *     <li>Each level gives one skill point ({@link PetSkills}); levels add no attributes by themselves.</li>
 * </ul>
 */
public final class PetLevels {
	/** Hits older than this (30 s) don't count as assists. */
	public static final int ASSIST_WINDOW = 600;

	/** Victim -> (pet -> game time of its last hit). */
	private static final Map<UUID, Map<UUID, Long>> HITS = new HashMap<>();
	/** Victim -> its health right before the pet hit being processed. */
	private static final Map<UUID, Float> HEALTH_BEFORE = new HashMap<>();

	/** Blocks a mount must carry its owner for {@link #MOUNT_TRAVEL_XP}. */
	public static final double MOUNT_TRAVEL_BLOCKS = 25.0;
	public static final float MOUNT_TRAVEL_XP = 1.0F;
	/** Moves longer than this in one tick are teleports, not travel. */
	private static final double MAX_STEP = 4.0;
	/** Share of the kill experience a mount gets when its rider kills. */
	public static final float MOUNT_KILL_SHARE = 0.5F;

	/** Mount -> where it was last tick while carrying its owner. */
	private static final Map<UUID, Vec3> MOUNT_POS = new HashMap<>();
	/** Mount -> blocks travelled toward the next travel experience. */
	private static final Map<UUID, Double> MOUNT_TRAVEL = new HashMap<>();

	private PetLevels() {
	}

	public static void init() {
		// Health right before a pet's hit, so the damage counted is what the victim really lost (armor included,
		// and the killing blow too, which AFTER_DAMAGE does not report).
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (petOf(source.getEntity()) != null) {
				HEALTH_BEFORE.put(entity.getUUID(), entity.getHealth());
			}
			return true;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> onDamage(entity, source));
		ServerLivingEntityEvents.AFTER_DEATH.register(PetLevels::onDeath);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				travel(player);
			}
			if (server.getTickCount() % 1200 == 0) {
				HEALTH_BEFORE.clear();
				MOUNT_POS.clear();
				pruneHits(server.overworld().getGameTime());
			}
		});
	}

	// ---------------------------------------------------------------- combat

	/** Mobs and players give experience; armor stands and the like don't. */
	private static boolean givesXp(LivingEntity victim) {
		return victim instanceof Mob || victim instanceof Player;
	}

	private static @Nullable Mob petOf(@Nullable Entity entity) {
		return entity instanceof Mob mob && Pets.isPet(mob) && mob.isAlive() ? mob : null;
	}

	private static void onDamage(LivingEntity victim, DamageSource source) {
		Float before = HEALTH_BEFORE.remove(victim.getUUID());
		if (before != null) {
			petDamage(victim, source, before - victim.getHealth());
		}
	}

	/** Damage XP and assist tracking for a pet's hit that took {@code dealt} health. */
	private static void petDamage(LivingEntity victim, DamageSource source, float dealt) {
		Mob pet = petOf(source.getEntity());
		if (pet == null || dealt <= 0.0F || !givesXp(victim) || Pets.sameTeam(pet, victim)) {
			return;
		}
		HITS.computeIfAbsent(victim.getUUID(), id -> new HashMap<>()).put(pet.getUUID(), victim.level().getGameTime());
		addXp(pet, Math.min(dealt, victim.getMaxHealth()) * PetProfiles.get(pet.getType()).damageXp());
	}

	private static void onDeath(LivingEntity victim, DamageSource source) {
		Float before = HEALTH_BEFORE.remove(victim.getUUID());
		if (before != null) {
			// The killing blow took whatever health was left.
			petDamage(victim, source, before);
		}
		Map<UUID, Long> hits = HITS.remove(victim.getUUID());
		if (!givesXp(victim) || !(victim.level() instanceof ServerLevel level)) {
			return;
		}
		Entity killer = source.getEntity() != null ? source.getEntity() : victim.getKillCredit();
		Mob killerPet = petOf(killer);
		if (killerPet != null && !Pets.sameTeam(killerPet, victim)) {
			addXp(killerPet, killXp(killerPet, victim));
		}

		// Battle from the saddle: the mount shares its rider's kill.
		Mob mount = killer instanceof Player rider ? saddledMount(rider) : null;
		if (mount != null && !Pets.sameTeam(mount, victim)) {
			addXp(mount, killXp(mount, victim) * MOUNT_KILL_SHARE);
		}

		boolean assistable = killer instanceof Player || killerPet != null;
		if (!assistable || hits == null) {
			return;
		}
		long now = level.getGameTime();
		for (Map.Entry<UUID, Long> hit : hits.entrySet()) {
			if (now - hit.getValue() > ASSIST_WINDOW || (killerPet != null && hit.getKey().equals(killerPet.getUUID()))) {
				continue;
			}
			Mob helper = petOf(PetRoster.findLoaded(level.getServer(), hit.getKey()));
			if (helper != null && !Pets.sameTeam(helper, victim)) {
				addXp(helper, killXp(helper, victim) * PetConfig.get().assistShare());
			}
		}
	}

	// ---------------------------------------------------------------- mounts

	/** The pet mount {@code player} is riding in the saddle (first seat), if it is theirs. */
	public static @Nullable Mob saddledMount(Player player) {
		return player.getVehicle() instanceof Mob mount && mount.getFirstPassenger() == player && mount.isAlive()
				&& Pets.isPet(mount) && PetCategory.of(mount) == PetCategory.MOUNT && Pets.isOwnedBy(mount, player) ? mount : null;
	}

	/** Travel experience: the distance the mount really moved with its owner in the saddle. */
	private static void travel(ServerPlayer player) {
		Mob mount = saddledMount(player);
		if (mount == null) {
			return;
		}
		Vec3 now = mount.position();
		Vec3 before = MOUNT_POS.put(mount.getUUID(), now);
		if (before == null) {
			return;
		}
		double step = now.distanceTo(before);
		if (step <= 0.0 || step > MAX_STEP) {
			return;
		}
		double travelled = MOUNT_TRAVEL.getOrDefault(mount.getUUID(), 0.0) + step;
		while (travelled >= MOUNT_TRAVEL_BLOCKS) {
			travelled -= MOUNT_TRAVEL_BLOCKS;
			addXp(mount, MOUNT_TRAVEL_XP);
		}
		MOUNT_TRAVEL.put(mount.getUUID(), travelled);
	}

	private static float killXp(Mob pet, LivingEntity victim) {
		return victim.getMaxHealth() * PetProfiles.get(pet.getType()).killXp();
	}

	private static void pruneHits(long now) {
		Iterator<Map<UUID, Long>> victims = HITS.values().iterator();
		while (victims.hasNext()) {
			Map<UUID, Long> hits = victims.next();
			hits.values().removeIf(time -> now - time > ASSIST_WINDOW);
			if (hits.isEmpty()) {
				victims.remove();
			}
		}
	}

	// ---------------------------------------------------------------- levels

	/** Adds experience, leveling the pet up as many times as it reaches. */
	public static void addXp(Mob pet, float amount) {
		PetData data = Pets.get(pet);
		// Summoned minions (an evoker's vexes) live for a short while: they stay at level 1 and never announce level-ups.
		if (data == null || amount <= 0.0F || PetMinions.isMinion(pet)) {
			return;
		}
		amount *= PetPassives.xpMultiplier(pet);
		PetProfile profile = PetProfiles.get(pet.getType());
		int level = Math.clamp(data.level(), 1, profile.maxLevel());
		if (level >= profile.maxLevel()) {
			return;
		}
		float xp = data.xp() + amount;
		int startLevel = level;
		while (level < profile.maxLevel() && xp >= profile.xpToNext(level)) {
			xp -= profile.xpToNext(level);
			level++;
		}
		if (level >= profile.maxLevel()) {
			xp = 0.0F;
		}
		pet.setAttached(PetAttachments.PET, data.withProgress(level, xp, profile.xpToNext(level)));
		if (level > startLevel) {
			// Every level makes the pet a little stronger: more max health, and the new health comes with it.
			PetSkills.apply(pet, true);
			onLevelUp(pet, level);
		}
	}

	/** Sets the level directly (experience inside the level goes back to 0). */
	public static void setLevel(Mob pet, int level) {
		PetData data = Pets.get(pet);
		if (data != null) {
			PetProfile profile = PetProfiles.get(pet.getType());
			int clamped = Math.clamp(level, 1, profile.maxLevel());
			pet.setAttached(PetAttachments.PET, data.withProgress(clamped, 0.0F, profile.xpToNext(clamped)));
			PetSkills.apply(pet, false);
		}
	}

	/**
	 * Like {@link #setLevel}, for the level command: going up celebrates the level-up, and going down gives the skill
	 * points back so none stay spent beyond the new level.
	 *
	 * @return the level the pet ended at
	 */
	public static int changeLevel(Mob pet, int requested) {
		PetData data = Pets.get(pet);
		if (data == null) {
			return 0;
		}
		PetProfile profile = PetProfiles.get(pet.getType());
		int level = Math.clamp(requested, 1, profile.maxLevel());
		int before = data.level();
		if (level < before) {
			PetSkills.reset(pet);
			data = Pets.get(pet);
		}
		pet.setAttached(PetAttachments.PET, data.withProgress(level, 0.0F, profile.xpToNext(level)));
		PetSkills.apply(pet, false);
		if (level > before) {
			onLevelUp(pet, level);
		}
		return level;
	}

	private static void onLevelUp(Mob pet, int level) {
		if (pet.level() instanceof ServerLevel serverLevel) {
			serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, pet.getX(), pet.getY(0.6), pet.getZ(), 20,
					pet.getBbWidth() / 2.0, pet.getBbHeight() / 2.0, pet.getBbWidth() / 2.0, 0.1);
			serverLevel.playSound(null, pet.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.8F, 1.2F);
			PetData data = Pets.get(pet);
			ServerPlayer owner = data == null ? null : serverLevel.getServer().getPlayerList().getPlayer(data.owner());
			if (owner != null) {
				owner.sendSystemMessage(Component.translatable(PetSkills.isMilestone(level)
						? "message.cmsj_pets.level_up.milestone" : "message.cmsj_pets.level_up", PetRoster.nameOf(pet), level));
			}
		}
	}

	/**
	 * Refreshes the experience the level needs (profiles may have changed with a data pack reload) and the
	 * skill modifiers. Called when a pet is loaded or captured.
	 */
	public static void refresh(Mob pet) {
		PetData data = Pets.get(pet);
		if (data == null) {
			return;
		}
		PetProfile profile = PetProfiles.get(pet.getType());
		int level = Math.clamp(data.level(), 1, profile.maxLevel());
		float needed = profile.xpToNext(level);
		if (level != data.level() || needed != data.xpNeeded()) {
			pet.setAttached(PetAttachments.PET, data.withProgress(level, level >= profile.maxLevel() ? 0.0F : data.xp(), needed));
		}
		PetSkills.apply(pet, false);
	}
}
