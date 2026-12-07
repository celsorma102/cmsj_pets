package com.cmsj.pet.kind;

import com.cmsj.mixin.CubeMobAccessor;
import com.cmsj.mixin.CubeMobMoveControlAccessor;
import com.cmsj.pet.PetAttachments;
import com.cmsj.pet.PetData;
import com.cmsj.pet.PetDowned;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.Pets;
import com.cmsj.pet.goal.PetGoals;
import com.cmsj.pet.level.PetLevels;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.illager.Evoker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The second batch of combat pets (polar bear, enderman, slime, evoker): their unique abilities and what each mob
 * needs to fight for its owner while keeping its vanilla attack:
 * <ul>
 *     <li>Slime: vanilla slimes only hurt players and iron golems by touch, so a pet slime hurts its target by touch,
 *     and it is steered towards its owner (slimes jump where they face and ignore paths).</li>
 *     <li>Evoker: the vexes it summons fight for its owner (as minions) instead of attacking the player.</li>
 * </ul>
 */
public final class PetFighters {
	public static final int MAUL_COOLDOWN = 100;
	public static final double MAUL_RADIUS = 2.5;
	public static final float MAUL_SHARE = 0.5F;
	public static final int FROST_RADIUS = 3;
	public static final double FROST_OWNER_RANGE = 16.0;
	public static final int INSTINCT_COOLDOWN = 300;
	public static final int INSTINCT_TICKS = 160;
	public static final double INSTINCT_RANGE = 16.0;
	public static final int SHADOW_STEP_COOLDOWN = 120;
	public static final double SHADOW_STEP_MIN = 4.0;
	public static final double SHADOW_STEP_MAX = 24.0;
	/** After a shadow step, the next melee hit within this many ticks deals double damage. */
	public static final int SHADOW_STEP_WINDOW = 60;
	public static final int SPLIT_COOLDOWN = 400;
	public static final int SPLIT_LIFE = 300;
	public static final int STICKY_COOLDOWN = 60;
	public static final int FANG_STORM_COOLDOWN = 60;
	public static final int FANG_STORM_COUNT = 6;
	public static final int VEX_LIFE = 600;
	public static final int LEGION_EXTRA = 2;
	/** Undying pact: once every 10 minutes. */
	public static final int PACT_COOLDOWN = 12000;
	public static final double PACT_RANGE = 16.0;

	/** Pet -> ability -> game time when it is ready again. */
	private static final Map<UUID, Map<PetStat, Long>> COOLDOWNS = new HashMap<>();
	/** Enderman -> game time until which its next hit is doubled. */
	private static final Map<UUID, Long> SHADOW_ARMED = new HashMap<>();
	/** Slime -> was it on the ground last tick (to see it land). */
	private static final Map<UUID, Boolean> ON_GROUND = new HashMap<>();
	/** Evokers whose just-summoned vexes get two more (Legion), done at the end of the tick. */
	private static final List<Vex> LEGION_QUEUE = new ArrayList<>();

	private PetFighters() {
	}

	public static void init() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> afterDamage(entity, source, damageTaken));
		ServerLivingEntityEvents.ALLOW_DEATH.register(PetFighters::allowDeath);
		ServerLivingEntityEvents.ALLOW_DEATH.register(SlimeSplit::allowDeath);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(SlimeSplit::allowDamage);
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Vex vex && !Pets.isPet(vex) && vex.getOwner() instanceof Mob evoker && Pets.isPet(evoker)) {
				adoptVex(level, vex, evoker);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(PetFighters::tickWorld);
	}

	// ---------------------------------------------------------------- helpers

	private static @Nullable Mob pet(@Nullable Entity entity) {
		return entity instanceof Mob mob && Pets.isPet(mob) && !PetDowned.isDowned(mob) ? mob : null;
	}

	private static boolean has(Mob pet, PetStat stat) {
		return PetSkills.stat(pet, stat) > 0.0F;
	}

	public static boolean ready(Mob pet, PetStat stat) {
		Long readyAt = COOLDOWNS.getOrDefault(pet.getUUID(), Map.of()).get(stat);
		return readyAt == null || pet.level().getGameTime() >= readyAt;
	}

	/** Forgets every cooldown of a pet (tests). */
	public static void resetCooldowns(Mob pet) {
		COOLDOWNS.remove(pet.getUUID());
	}

	private static boolean use(Mob pet, PetStat stat, int cooldown) {
		if (has(pet, stat) && ready(pet, stat)) {
			COOLDOWNS.computeIfAbsent(pet.getUUID(), id -> new EnumMap<>(PetStat.class)).put(stat, pet.level().getGameTime() + com.cmsj.pet.PetConfig.cooldown(cooldown));
			return true;
		}
		return false;
	}

	private static boolean isEnemyOf(Entity pet, LivingEntity entity) {
		return entity.isAlive() && !Pets.sameTeam(pet, entity) && !(entity instanceof Player)
				&& (entity instanceof Enemy || entity instanceof Mob mob && mob.getTarget() != null && Pets.sameTeam(pet, mob.getTarget()));
	}

	private static List<Mob> teamPets(ServerLevel level, UUID owner, Entity center, double range) {
		return level.getEntitiesOfClass(Mob.class, center.getBoundingBox().inflate(range),
				mob -> mob.isAlive() && Pets.isPet(mob) && owner.equals(Pets.teamOf(mob)) && !PetDowned.isDowned(mob));
	}

	private static void effect(LivingEntity entity, Holder<MobEffect> effect, int ticks, int amplifier) {
		entity.addEffect(new MobEffectInstance(effect, ticks, amplifier, false, true));
	}

	private static @Nullable LivingEntity fightTarget(Mob pet) {
		LivingEntity target = pet.getTarget();
		return target != null && target.isAlive() && !Pets.sameTeam(pet, target) ? target : null;
	}

	// ---------------------------------------------------------------- over time

	/** Called every server tick for every standing pet (minions included). */
	public static void tick(Mob pet) {
		if (!(pet.level() instanceof ServerLevel level) || !pet.isAlive()) {
			return;
		}
		LivingEntity target = fightTarget(pet);
		if (pet instanceof AbstractCubeMob slime) {
			tickSlime(level, slime, target);
		}
		if (has(pet, PetStat.FROST_WALK) && (pet.tickCount + pet.getId()) % 2 == 0) {
			freeze(level, pet);
			Player owner = Pets.getOwner(pet);
			if (owner != null && owner.distanceToSqr(pet) <= FROST_OWNER_RANGE * FROST_OWNER_RANGE) {
				freeze(level, owner);
			}
		}
		if (pet instanceof Enderman enderman && target != null) {
			double distance = enderman.distanceTo(target);
			if (distance > SHADOW_STEP_MIN && distance < SHADOW_STEP_MAX && use(enderman, PetStat.SHADOW_STEP, SHADOW_STEP_COOLDOWN)) {
				shadowStep(level, enderman, target);
			}
		}
	}

	private static void tickSlime(ServerLevel level, AbstractCubeMob slime, @Nullable LivingEntity target) {
		// Vanilla slimes only hurt players and iron golems they touch: a pet slime hurts whatever it fights.
		if (target != null && slime.getBoundingBox().inflate(0.2).intersects(target.getBoundingBox())) {
			((CubeMobAccessor) slime).cmsj$dealDamage(target);
		}
		boolean onGround = slime.onGround();
		Boolean wasOnGround = ON_GROUND.put(slime.getUUID(), onGround);
		if (onGround && Boolean.FALSE.equals(wasOnGround) && target != null && has(slime, PetStat.CRUSH)) {
			crush(level, slime);
		}
		if (target != null && !PetMinions.isMinion(slime) && use(slime, PetStat.SPLIT, SPLIT_COOLDOWN)) {
			split(level, slime, target);
		}
	}

	/**
	 * Steers a pet slime: slimes jump where they face and ignore paths. Called by the follow goal instead of the
	 * navigation.
	 */
	public static boolean steer(Mob mob, Entity towards, double speed) {
		if (!(mob instanceof AbstractCubeMob) || !(mob.getMoveControl() instanceof CubeMobMoveControlAccessor control)) {
			return false;
		}
		float yRot = (float) (Mth.atan2(towards.getZ() - mob.getZ(), towards.getX() - mob.getX()) * Mth.RAD_TO_DEG) - 90.0F;
		control.cmsj$setDirection(yRot, false);
		control.cmsj$setWantedMovement(speed);
		return true;
	}

	// ---------------------------------------------------------------- polar bear

	/** Frost walk: water around the walker's feet freezes into frosted ice, like the Frost Walker enchantment. */
	public static void freeze(ServerLevel level, LivingEntity walker) {
		if (!walker.onGround()) {
			return;
		}
		BlockPos below = walker.blockPosition().below();
		BlockState ice = Blocks.FROSTED_ICE.defaultBlockState();
		for (BlockPos pos : BlockPos.betweenClosed(below.offset(-FROST_RADIUS, 0, -FROST_RADIUS), below.offset(FROST_RADIUS, 0, FROST_RADIUS))) {
			if (pos.distSqr(below) > FROST_RADIUS * FROST_RADIUS) {
				continue;
			}
			BlockState state = level.getBlockState(pos);
			if (state.is(Blocks.WATER) && state.getFluidState().isSource() && level.getBlockState(pos.above()).isAir()) {
				BlockPos at = pos.immutable();
				level.setBlockAndUpdate(at, ice);
				level.scheduleTick(at, Blocks.FROSTED_ICE, Mth.nextInt(walker.getRandom(), 60, 120));
			}
		}
	}

	private static void maul(ServerLevel level, Mob bear, LivingEntity victim, float damage) {
		DamageSource source = level.damageSources().mobAttack(bear);
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(MAUL_RADIUS),
				entity -> entity != victim && isEnemyOf(bear, entity))) {
			near.hurtServer(level, source, damage * MAUL_SHARE);
			near.knockback(0.8, victim.getX() - near.getX(), victim.getZ() - near.getZ(), source, damage);
		}
		victim.knockback(0.8, bear.getX() - victim.getX(), bear.getZ() - victim.getZ(), source, damage);
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, victim.getX(), victim.getY(0.5), victim.getZ(), 3, 0.8, 0.2, 0.8, 0.0);
		level.sendParticles(ParticleTypes.SNOWFLAKE, victim.getX(), victim.getY(0.5), victim.getZ(), 20, 1.0, 0.3, 1.0, 0.05);
		level.playSound(null, bear.blockPosition(), SoundEvents.POLAR_BEAR_WARNING, SoundSource.NEUTRAL, 1.0F, 0.8F);
	}

	// ---------------------------------------------------------------- enderman

	private static void shadowStep(ServerLevel level, Enderman enderman, LivingEntity target) {
		Vec3 behind = target.position().subtract(Vec3.directionFromRotation(0.0F, target.getYRot()).scale(1.5));
		double fromX = enderman.getX();
		double fromY = enderman.getY();
		double fromZ = enderman.getZ();
		if (enderman.teleport(behind.x, target.getY(), behind.z)) {
			SHADOW_ARMED.put(enderman.getUUID(), level.getGameTime() + SHADOW_STEP_WINDOW);
			enderman.lookAt(target, 180.0F, 180.0F);
			level.sendParticles(ParticleTypes.PORTAL, fromX, fromY + 1.0, fromZ, 30, 0.3, 1.0, 0.3, 0.2);
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, enderman.getX(), enderman.getY(1.0), enderman.getZ(), 30, 0.3, 1.0, 0.3, 0.05);
			level.playSound(null, enderman.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 1.0F, 0.7F);
		}
	}

	/** Void pocket: an empty-handed click on a pet enderman with it opens the owner's ender chest. */
	public static boolean openVoidPocket(ServerPlayer player, Mob pet) {
		if (!(pet instanceof Enderman) || !has(pet, PetStat.VOID_POCKET) || PetDowned.isDowned(pet)) {
			return false;
		}
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory, player.getEnderChestInventory()),
				Component.translatable("container.cmsj_pets.void_pocket", pet.getDisplayName())));
		pet.level().playSound(null, pet.blockPosition(), SoundEvents.ENDER_CHEST_OPEN, SoundSource.NEUTRAL, 0.6F, 1.2F);
		return true;
	}

	// ---------------------------------------------------------------- slime

	private static void crush(ServerLevel level, AbstractCubeMob slime) {
		double radius = 1.0 + slime.getBbWidth();
		float damage = (float) slime.getAttributeValue(Attributes.ATTACK_DAMAGE);
		DamageSource source = level.damageSources().mobAttack(slime);
		boolean any = false;
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, slime.getBoundingBox().inflate(radius, 0.5, radius),
				entity -> isEnemyOf(slime, entity))) {
			near.hurtServer(level, source, damage);
			effect(near, MobEffects.SLOWNESS, 40, 1);
			any = true;
		}
		if (any) {
			level.sendParticles(ParticleTypes.ITEM_SLIME, slime.getX(), slime.getY(), slime.getZ(), 40, radius / 2.0, 0.1, radius / 2.0, 0.1);
			level.playSound(null, slime.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 1.0F, 0.6F);
		}
	}

	private static void split(ServerLevel level, AbstractCubeMob slime, LivingEntity target) {
		PetData data = Pets.get(slime);
		if (data == null) {
			return;
		}
		int size = Math.max(1, slime.getSize() / 2);
		for (int i = 0; i < 2; i++) {
			Mob minion = PetMinions.spawn(level, EntityTypes.SLIME, data.owner(), slime.position().add(i == 0 ? 0.7 : -0.7, 0.3, 0.0), SPLIT_LIFE, target);
			if (minion instanceof AbstractCubeMob small) {
				small.setSize(size, true);
				PetLevels.refresh(small);
				small.setHealth(small.getMaxHealth());
			}
		}
		level.playSound(null, slime.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 1.0F, 1.4F);
	}

	// ---------------------------------------------------------------- evoker

	/** A vex summoned by a pet evoker fights for the evoker's owner for a while. */
	private static void adoptVex(ServerLevel level, Vex vex, Mob evoker) {
		PetData data = Pets.get(evoker);
		if (data == null) {
			return;
		}
		vex.setAttached(PetAttachments.PET, PetData.of(data.owner()));
		vex.setAttached(PetAttachments.MINION, level.getGameTime() + VEX_LIFE);
		PetGoals.apply(vex);
		PetLevels.refresh(vex);
		vex.setHealth(vex.getMaxHealth());
		LivingEntity target = fightTarget(evoker);
		if (target != null) {
			vex.setTarget(target);
		}
		if (use(evoker, PetStat.LEGION, 40)) {
			// Not while the vex is being added: the extra ones join at the end of the tick.
			LEGION_QUEUE.add(vex);
		}
	}

	private static void legion(Vex first) {
		if (!(first.level() instanceof ServerLevel level) || !(first.getOwner() instanceof Mob evoker) || !first.isAlive()) {
			return;
		}
		PetData data = Pets.get(evoker);
		if (data == null) {
			return;
		}
		for (int i = 0; i < LEGION_EXTRA; i++) {
			Mob minion = PetMinions.spawn(level, EntityTypes.VEX, data.owner(), first.position().add(i == 0 ? 0.8 : -0.8, 0.5, 0.0),
					VEX_LIFE, fightTarget(evoker));
			if (minion instanceof Vex vex) {
				vex.setOwner(evoker);
				vex.setBoundOrigin(evoker.blockPosition());
				vex.setLimitedLife(VEX_LIFE);
			}
		}
		level.playSound(null, evoker.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.NEUTRAL, 1.0F, 0.8F);
	}

	private static void fangStorm(ServerLevel level, Mob evoker, LivingEntity victim) {
		double y = victim.getY();
		for (int i = 0; i < FANG_STORM_COUNT; i++) {
			float angle = (float) (i * Math.PI * 2.0 / FANG_STORM_COUNT);
			level.addFreshEntity(new EvokerFangs(level, victim.getX() + Mth.cos(angle) * 1.6, y, victim.getZ() + Mth.sin(angle) * 1.6,
					angle, 4 + i, evoker));
		}
	}

	/** Undying pact: the owner near a pet evoker with it survives a deadly blow, like with a totem. */
	private static boolean allowDeath(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof ServerPlayer player) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
				|| player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.TOTEM_OF_UNDYING)
				|| player.getItemInHand(InteractionHand.OFF_HAND).is(Items.TOTEM_OF_UNDYING)) {
			// A real totem in hand saves the player first.
			return true;
		}
		ServerLevel level = player.level();
		for (Mob pet : teamPets(level, player.getUUID(), player, PACT_RANGE)) {
			if (pet instanceof Evoker && use(pet, PetStat.UNDYING_PACT, PACT_COOLDOWN)) {
				player.setHealth(1.0F);
				player.removeAllEffects();
				player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
				player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
				player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
				level.broadcastEntityEvent(player, (byte) 35);
				level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pet.getX(), pet.getY(1.0), pet.getZ(), 20, 0.3, 0.5, 0.3, 0.3);
				level.playSound(null, pet.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.NEUTRAL, 1.0F, 1.0F);
				return false;
			}
		}
		return true;
	}

	// ---------------------------------------------------------------- damage

	/** Damage changes of these uniques, called from {@code PetAbilities.modifyDamage}. */
	public static float modifyDamage(LivingEntity victim, ServerLevel level, DamageSource source, float damage) {
		Mob attacker = pet(source.getEntity());
		if (attacker != null && source.getDirectEntity() == attacker && !Pets.sameTeam(attacker, victim)) {
			Long armed = SHADOW_ARMED.remove(attacker.getUUID());
			if (armed != null && level.getGameTime() <= armed) {
				damage *= 2.0F;
				level.sendParticles(ParticleTypes.REVERSE_PORTAL, victim.getX(), victim.getY(0.6), victim.getZ(), 20, 0.3, 0.4, 0.3, 0.1);
			}
		}
		return damage;
	}

	private static void afterDamage(LivingEntity victim, DamageSource source, float damageTaken) {
		if (!(victim.level() instanceof ServerLevel level) || damageTaken <= 0.0F) {
			return;
		}
		Mob attacker = pet(source.getEntity());
		if (attacker != null && !Pets.sameTeam(attacker, victim)) {
			if (source.getDirectEntity() == attacker && use(attacker, PetStat.MAUL, MAUL_COOLDOWN)) {
				maul(level, attacker, victim, damageTaken);
			}
			if (source.getDirectEntity() instanceof EvokerFangs && victim.isAlive() && use(attacker, PetStat.FANG_STORM, FANG_STORM_COOLDOWN)) {
				fangStorm(level, attacker, victim);
			}
		}
		Entity hitterEntity = source.getEntity();
		LivingEntity hitter = hitterEntity instanceof LivingEntity living && living != victim ? living : null;
		if (hitter == null || Pets.sameTeam(victim, hitter)) {
			return;
		}
		Mob defender = pet(victim);
		if (defender != null && source.getDirectEntity() == hitter && use(defender, PetStat.STICKY_BODY, STICKY_COOLDOWN)) {
			effect(hitter, MobEffects.SLOWNESS, 40, 3);
			effect(hitter, MobEffects.WEAKNESS, 40, 0);
			level.sendParticles(ParticleTypes.ITEM_SLIME, hitter.getX(), hitter.getY(0.5), hitter.getZ(), 20, 0.3, 0.4, 0.3, 0.05);
		}
		if (victim instanceof ServerPlayer player && hitter.isAlive()) {
			for (Mob pet : teamPets(level, player.getUUID(), player, INSTINCT_RANGE)) {
				if (use(pet, PetStat.PROTECTIVE_INSTINCT, INSTINCT_COOLDOWN)) {
					effect(pet, MobEffects.STRENGTH, INSTINCT_TICKS, 0);
					effect(pet, MobEffects.RESISTANCE, INSTINCT_TICKS, 0);
					pet.setTarget(hitter);
					level.sendParticles(ParticleTypes.ANGRY_VILLAGER, pet.getX(), pet.getY(1.0), pet.getZ(), 5, 0.4, 0.3, 0.4, 0.0);
					level.playSound(null, pet.blockPosition(), SoundEvents.POLAR_BEAR_WARNING, SoundSource.NEUTRAL, 1.2F, 1.0F);
				}
			}
		}
	}

	private static void tickWorld(MinecraftServer server) {
		if (!LEGION_QUEUE.isEmpty()) {
			List<Vex> queued = new ArrayList<>(LEGION_QUEUE);
			LEGION_QUEUE.clear();
			queued.forEach(PetFighters::legion);
		}
		if (server.getTickCount() % 6000 == 0) {
			ON_GROUND.clear();
			SHADOW_ARMED.clear();
		}
	}
}
