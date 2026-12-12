package com.cmsj.pet.kind.combat;

import com.cmsj.pet.PetMinions;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

import static com.cmsj.pet.PetHelpers.fightTarget;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.melee;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Cave spider: neurotoxin, brood and antivenom. */
public final class CaveSpiderKind implements PetKind {
	public static final int BROOD_COOLDOWN = 400;
	public static final int BROOD_LIFE = 300;
	public static final int BROOD_SIZE = 2;
	public static final double OWNER_RANGE = 16.0;

	@Override
	public SkillTree tree() {
		return SkillTrees.get("cave_spider");
	}

	@Override
	public void tick(ServerLevel level, Mob spider) {
		LivingEntity target = fightTarget(spider);
		if (target != null && !PetMinions.isMinion(spider) && PetCooldowns.use(spider, PetStat.BROOD, BROOD_COOLDOWN)) {
			brood(level, spider, target);
		}
		if (spider.tickCount % 10 == 0 && has(spider, PetStat.ANTIVENOM)) {
			spider.removeEffect(MobEffects.POISON);
			ServerPlayer owner = nearOwner(spider, OWNER_RANGE);
			if (owner != null) {
				owner.removeEffect(MobEffects.POISON);
			}
		}
	}

	private static void brood(ServerLevel level, Mob spider, LivingEntity target) {
		UUID owner = Pets.teamOf(spider);
		if (owner == null) {
			return;
		}
		for (int i = 0; i < BROOD_SIZE; i++) {
			Vec3 at = spider.position().add(spider.getRandom().nextDouble() * 2.0 - 1.0, 0.0, spider.getRandom().nextDouble() * 2.0 - 1.0);
			PetMinions.spawn(level, EntityTypes.CAVE_SPIDER, owner, at, BROOD_LIFE, target);
		}
		level.playSound(null, spider.blockPosition(), SoundEvents.SPIDER_AMBIENT, SoundSource.HOSTILE, 1.0F, 1.5F);
	}

	/** Neurotoxin: a bite poisons harder and makes the victim dizzy. */
	@Override
	public void afterHit(ServerLevel level, Mob spider, LivingEntity victim, DamageSource source, float damage) {
		if (melee(source) && has(spider, PetStat.NEUROTOXIN) && victim.isAlive()) {
			victim.addEffect(new MobEffectInstance(MobEffects.POISON, 140, 1), spider);
			victim.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0), spider);
		}
	}
}
