package com.cmsj.pet.kind.combat;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.fightTarget;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.isEnemyOf;
import static com.cmsj.pet.PetHelpers.melee;
import static com.cmsj.pet.PetHelpers.toggleModifier;

/** Piglin brute: axe blow, bastion guard and unshaken. */
public final class PiglinBruteKind extends PiglinKind {
	public static final int SHIELD_BREAK_TICKS = 100;
	public static final float ARMORED_BONUS = 0.2F;
	public static final int GUARD_COOLDOWN = 300;
	public static final double GUARD_RANGE = 8.0;
	private static final Identifier UNSHAKEN_ID = Cmsj_pets.id("unshaken");

	public PiglinBruteKind() {
		super("piglin_brute");
	}

	@Override
	public void tick(ServerLevel level, Mob brute) {
		super.tick(level, brute);
		// Bastion guard: draws the enemies around on itself.
		if (fightTarget(brute) != null && has(brute, PetStat.BASTION_GUARD) && PetCooldowns.use(brute, PetStat.BASTION_GUARD, GUARD_COOLDOWN)) {
			for (Mob enemy : level.getEntitiesOfClass(Mob.class, brute.getBoundingBox().inflate(GUARD_RANGE),
					mob -> isEnemyOf(brute, mob) && mob.canAttack(brute))) {
				enemy.setTarget(brute);
			}
			brute.playSound(SoundEvents.PIGLIN_BRUTE_ANGRY, 1.5F, 0.8F);
		}
		// Unshaken: below half health, Resistance and no knockback.
		boolean low = has(brute, PetStat.UNSHAKEN) && brute.getHealth() < brute.getMaxHealth() / 2.0F;
		toggleModifier(brute, Attributes.KNOCKBACK_RESISTANCE, UNSHAKEN_ID, 1.0, AttributeModifier.Operation.ADD_VALUE, low);
		if (low && brute.tickCount % 10 == 0) {
			effect(brute, MobEffects.RESISTANCE, 20, 0);
		}
	}

	/** Axe blow: a raised shield goes down (players can't raise it for a while) and armored targets take more. */
	@Override
	public float modifyDamageDealt(ServerLevel level, Mob brute, LivingEntity victim, DamageSource source, float damage) {
		damage = super.modifyDamageDealt(level, brute, victim, source, damage);
		if (!melee(source) || !has(brute, PetStat.AXE_BLOW)) {
			return damage;
		}
		breakShield(victim);
		return victim.getArmorValue() > 0 ? damage * (1.0F + ARMORED_BONUS) : damage;
	}

	/** A raised shield goes down; a player can't raise it again for a while. */
	public static void breakShield(LivingEntity victim) {
		if (victim.isBlocking()) {
			ItemStack shield = victim.getUseItem();
			victim.stopUsingItem();
			if (victim instanceof Player player) {
				player.getCooldowns().addCooldown(shield, SHIELD_BREAK_TICKS);
			}
			victim.playSound(SoundEvents.SHIELD_BREAK.value(), 1.0F, 1.0F);
		}
	}
}
