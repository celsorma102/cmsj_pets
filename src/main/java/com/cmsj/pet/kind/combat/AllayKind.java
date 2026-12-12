package com.cmsj.pet.kind.combat;

import com.cmsj.pet.PetData;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.kind.PetKinds;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.item.ItemEntity;

import java.util.ArrayList;
import java.util.List;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.fightTarget;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.isEnemyOf;
import static com.cmsj.pet.PetHelpers.nearOwner;

/**
 * Allay: its sharp note attack, symphony, lullaby and magnet. It likes its owner, so it fetches items for them like a
 * vanilla allay given an item.
 */
public final class AllayKind implements PetKind {
	public static final int NOTE_INTERVAL = 60;
	public static final float NOTE_BASE_DAMAGE = 1.0F;
	public static final double NOTE_RANGE = 10.0;
	public static final int LULLABY_COOLDOWN = 200;

	@Override
	public SkillTree tree() {
		return SkillTrees.get("allay");
	}

	@Override
	public void tick(ServerLevel level, Mob allay) {
		int time = allay.tickCount + allay.getId();
		PetData data = Pets.get(allay);
		if (allay.tickCount % 20 == 0 && allay instanceof Allay vanilla && data != null) {
			vanilla.getBrain().setMemory(MemoryModuleType.LIKED_PLAYER, data.owner());
		}
		LivingEntity target = fightTarget(allay);
		if (time % NOTE_INTERVAL == 0 && target != null && allay.distanceToSqr(target) <= NOTE_RANGE * NOTE_RANGE) {
			note(level, allay, target);
		}
		if (time % 20 == 0 && has(allay, PetStat.MAGNET)) {
			magnet(level, allay);
		}
		if (time % 10 == 0 && has(allay, PetStat.LULLABY) && PetCooldowns.ready(allay, PetStat.LULLABY)) {
			lullaby(level, allay);
		}
	}

	/** The allay's sharp note: magic damage at its target (and, with Symphony, two more enemies). */
	private static void note(ServerLevel level, Mob allay, LivingEntity target) {
		float damage = NOTE_BASE_DAMAGE + PetSkills.stat(allay, PetStat.NOTE_DAMAGE);
		List<LivingEntity> hit = new ArrayList<>();
		hit.add(target);
		if (has(allay, PetStat.SYMPHONY)) {
			for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(6.0),
					entity -> entity != target && isEnemyOf(allay, entity))) {
				if (hit.size() >= 3) {
					break;
				}
				hit.add(near);
			}
		}
		for (LivingEntity victim : hit) {
			victim.hurtServer(level, level.damageSources().indirectMagic(allay, allay), damage);
			level.sendParticles(ParticleTypes.NOTE, victim.getX(), victim.getY(1.1), victim.getZ(), 3, 0.3, 0.2, 0.3, 1.0);
		}
		level.playSound(null, allay.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 1.0F, 1.5F);
	}

	/** Magnet: items around the owner fly to them. */
	private static void magnet(ServerLevel level, Mob allay) {
		ServerPlayer owner = nearOwner(allay, 32.0);
		if (owner == null) {
			return;
		}
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, owner.getBoundingBox().inflate(8.0),
				item -> item.isAlive() && !item.hasPickUpDelay())) {
			PetKinds.giveTo(owner, item);
		}
	}

	/** Lullaby: the enemies around slow down and forget the owner's side. */
	private static void lullaby(ServerLevel level, Mob allay) {
		boolean any = false;
		for (Mob mob : level.getEntitiesOfClass(Mob.class, allay.getBoundingBox().inflate(6.0), mob -> isEnemyOf(allay, mob))) {
			effect(mob, MobEffects.SLOWNESS, 60, 2);
			if (mob.getTarget() != null && Pets.sameTeam(allay, mob.getTarget())) {
				mob.setTarget(null);
			}
			any = true;
		}
		if (any) {
			PetCooldowns.start(allay, PetStat.LULLABY, LULLABY_COOLDOWN);
			level.sendParticles(ParticleTypes.NOTE, allay.getX(), allay.getY(1.0), allay.getZ(), 12, 2.0, 0.5, 2.0, 1.0);
			level.playSound(null, allay.blockPosition(), SoundEvents.ALLAY_ITEM_GIVEN, SoundSource.NEUTRAL, 1.0F, 0.7F);
		}
	}
}
