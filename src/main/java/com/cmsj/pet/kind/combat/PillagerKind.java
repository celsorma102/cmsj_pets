package com.cmsj.pet.kind.combat;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.PetData;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.isEnemyOf;
import static com.cmsj.pet.PetHelpers.teamPets;

/** Pillager: war fireworks, war banner and formation. */
public final class PillagerKind implements PetKind {
	public static final int FIREWORK_EVERY = 4;
	public static final double FIREWORK_RADIUS = 3.0;
	public static final float FIREWORK_DAMAGE = 4.0F;
	public static final double BANNER_RANGE = 12.0;
	public static final float BANNER_BONUS = 0.1F;
	public static final double FORMATION_RANGE = 8.0;
	public static final double FORMATION_ARMOR = 2.0;
	public static final double FORMATION_MAX = 6.0;
	private static final Identifier FORMATION_ID = Cmsj_pets.id("formation");
	/** Bolts that hit since the last firework, per pillager. */
	private static final Map<UUID, Integer> HITS = new HashMap<>();

	@Override
	public SkillTree tree() {
		return SkillTrees.get("pillager");
	}

	/** Formation: armor for each other illager of the owner around. */
	@Override
	public void tick(ServerLevel level, Mob pillager) {
		if (pillager.tickCount % 20 != 0) {
			return;
		}
		AttributeInstance armor = pillager.getAttribute(Attributes.ARMOR);
		if (armor == null) {
			return;
		}
		armor.removeModifier(FORMATION_ID);
		PetData data = Pets.get(pillager);
		if (data == null || !has(pillager, PetStat.FORMATION)) {
			return;
		}
		long others = teamPets(level, data.owner(), pillager, FORMATION_RANGE).stream()
				.filter(mob -> mob != pillager && mob instanceof AbstractIllager).count();
		if (others > 0) {
			armor.addTransientModifier(new AttributeModifier(FORMATION_ID, Math.min(FORMATION_MAX, FORMATION_ARMOR * others),
					AttributeModifier.Operation.ADD_VALUE));
		}
	}

	/** War fireworks: every 4th bolt that hits bursts and hurts the enemies around the target. */
	@Override
	public void afterHit(ServerLevel level, Mob pillager, LivingEntity victim, DamageSource source, float damage) {
		if (!(source.getDirectEntity() instanceof AbstractArrow) || !has(pillager, PetStat.WAR_FIREWORKS)) {
			return;
		}
		int hits = HITS.merge(pillager.getUUID(), 1, Integer::sum);
		if (hits < FIREWORK_EVERY) {
			return;
		}
		HITS.remove(pillager.getUUID());
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(FIREWORK_RADIUS),
				entity -> entity == victim ? entity.isAlive() : isEnemyOf(pillager, entity))) {
			// A blast of its own, not the bolt again: the bolt's hurt cooldown doesn't stop it.
			near.damageCooldownTime = 0;
			near.hurtServer(level, level.damageSources().explosion(pillager, pillager), FIREWORK_DAMAGE);
		}
		level.sendParticles(ParticleTypes.FIREWORK, victim.getX(), victim.getY(0.5), victim.getZ(), 40, 1.0, 1.0, 1.0, 0.15);
		level.playSound(null, victim.blockPosition(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.HOSTILE, 1.5F, 1.0F);
	}

	/** War banner: the owner's pets near a pillager with a banner on its head hit harder (any attacking pet). */
	public static float underBanner(ServerLevel level, Mob attacker, float damage) {
		PetData data = Pets.get(attacker);
		if (data == null) {
			return damage;
		}
		boolean banner = teamPets(level, data.owner(), attacker, BANNER_RANGE).stream()
				.anyMatch(mob -> mob.getType() == EntityTypes.PILLAGER && has(mob, PetStat.WAR_BANNER)
						&& mob.getItemBySlot(EquipmentSlot.HEAD).is(ItemTags.BANNERS));
		return banner ? damage * (1.0F + BANNER_BONUS) : damage;
	}
}
