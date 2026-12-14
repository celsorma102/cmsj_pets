package com.cmsj.pet.kind.combat;

import com.cmsj.pet.PetHelpers;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.melee;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Wither skeleton: decay, skull collector and soul shield. */
public final class WitherSkeletonKind implements PetKind {
	public static final int DECAY_MAX_AMPLIFIER = 2;
	public static final float SKULL_CHANCE = 0.15F;
	public static final double OWNER_RANGE = 16.0;

	@Override
	public SkillTree tree() {
		return SkillTrees.get("wither_skeleton");
	}

	/** Soul shield: the owner nearby is spared Wither and, while burning, resists fire. */
	@Override
	public void tick(ServerLevel level, Mob skeleton) {
		if (skeleton.tickCount % 10 != 0 || !has(skeleton, PetStat.SOUL_SHIELD)) {
			return;
		}
		ServerPlayer owner = nearOwner(skeleton, OWNER_RANGE);
		if (owner != null) {
			owner.removeEffect(MobEffects.WITHER);
			if (owner.isOnFire() || owner.isInLava()) {
				owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, false, true));
			}
		}
	}

	/** Decay: each hit makes the Wither stronger. */
	@Override
	public void afterHit(ServerLevel level, Mob skeleton, LivingEntity victim, DamageSource source, float damage) {
		if ((melee(source) || PetHelpers.bullet(source)) && has(skeleton, PetStat.DECAY) && victim.isAlive()) {
			// Runs before the vanilla hit adds Wither I, which never lowers a stronger Wither.
			MobEffectInstance wither = victim.getEffect(MobEffects.WITHER);
			int amplifier = wither == null ? 0 : Math.min(DECAY_MAX_AMPLIFIER, wither.getAmplifier() + 1);
			victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, amplifier), skeleton);
		}
	}

	/** Skull collector: a kill may drop the victim's head. */
	@Override
	public void afterKill(ServerLevel level, Mob skeleton, LivingEntity victim, DamageSource source) {
		if (!has(skeleton, PetStat.SKULL_COLLECTOR) || Pets.isPet(victim) || skeleton.getRandom().nextFloat() >= SKULL_CHANCE) {
			return;
		}
		Item head = headOf(victim);
		if (head != null) {
			victim.spawnAtLocation(level, head);
		}
	}

	/** The head a mob drops, if it has one. */
	public static @Nullable Item headOf(Entity entity) {
		EntityType<?> type = entity.getType();
		if (type == EntityTypes.SKELETON || type == EntityTypes.STRAY || type == EntityTypes.BOGGED) {
			return Items.SKELETON_SKULL;
		}
		if (type == EntityTypes.WITHER_SKELETON) {
			return Items.WITHER_SKELETON_SKULL;
		}
		if (type == EntityTypes.ZOMBIE || type == EntityTypes.HUSK || type == EntityTypes.DROWNED) {
			return Items.ZOMBIE_HEAD;
		}
		if (type == EntityTypes.CREEPER) {
			return Items.CREEPER_HEAD;
		}
		if (type == EntityTypes.PIGLIN || type == EntityTypes.PIGLIN_BRUTE) {
			return Items.PIGLIN_HEAD;
		}
		return null;
	}
}
