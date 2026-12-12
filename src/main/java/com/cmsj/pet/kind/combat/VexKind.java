package com.cmsj.pet.kind.combat;

import com.cmsj.mixin.MobAccessor;
import com.cmsj.mixin.VexAccessor;
import com.cmsj.pet.PetMinions;
import com.cmsj.pet.PetOrder;
import com.cmsj.pet.Pets;
import com.cmsj.pet.goal.PetFollowOwnerGoal;
import com.cmsj.pet.goal.VexSummonerTargetGoal;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vex;

import static com.cmsj.pet.PetHelpers.fightTarget;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.melee;
import static com.cmsj.pet.PetHelpers.owner;

/**
 * Vex: phantom blade, phase (vex mixin) and ethereal. A pet vex never fades away; it hovers around its owner and
 * appears by their side when far.
 */
public final class VexKind implements PetKind {
	public static final float ARMOR_IGNORED = 0.3F;
	public static final float DODGE_CHANCE = 0.25F;
	public static final double FOLLOW_START = 8.0;
	public static final double TELEPORT_DISTANCE = 48.0;

	@Override
	public SkillTree tree() {
		return SkillTrees.get("vex");
	}

	@Override
	public void prepare(Mob pet) {
		if (pet instanceof Vex vex) {
			((VexAccessor) vex).cmsj$setHasLimitedLife(false);
			((MobAccessor) vex).cmsj$getGoalSelector().removeAllGoals(goal -> goal instanceof PetFollowOwnerGoal);
			if (PetMinions.isMinion(vex)) {
				// Summoned by an evoker: fights what the evoker fights, not only what it was summoned against.
				((MobAccessor) vex).cmsj$getTargetSelector().addGoal(0, new VexSummonerTargetGoal(vex));
			}
		}
	}

	@Override
	public void tick(ServerLevel level, Mob pet) {
		if (!(pet instanceof Vex vex) || vex.tickCount % 10 != 0) {
			return;
		}
		ServerPlayer owner = owner(vex);
		if (Pets.getOrder(vex) == PetOrder.STAY) {
			if (vex.getBoundOrigin() == null || vex.getBoundOrigin().distSqr(vex.blockPosition()) > 64) {
				vex.setBoundOrigin(vex.blockPosition());
			}
			return;
		}
		if (owner == null || owner.level() != level || Pets.getOrder(vex) != PetOrder.FOLLOW) {
			return;
		}
		vex.setBoundOrigin(owner.blockPosition().above(2));
		double distance = vex.distanceTo(owner);
		if (distance > TELEPORT_DISTANCE) {
			vex.snapTo(owner.getX(), owner.getY() + 1.5, owner.getZ(), vex.getYRot(), vex.getXRot());
		} else if (distance > FOLLOW_START && fightTarget(vex) == null) {
			vex.getMoveControl().setWantedPosition(owner.getX(), owner.getY() + 1.5, owner.getZ(), 1.0);
		}
	}

	/** Phase: does this vex fly through walls? Without it, a pet vex bumps into them. Runs on both sides. */
	public static boolean phases(Mob vex) {
		return !Pets.isPet(vex) || has(vex, PetStat.PHASE);
	}

	/** Phantom blade: the hit lands as if the target wore 30% less armor. */
	@Override
	public float modifyDamageDealt(ServerLevel level, Mob vex, LivingEntity victim, DamageSource source, float damage) {
		if (!melee(source) || !has(vex, PetStat.PHANTOM_BLADE) || victim.getArmorValue() <= 0) {
			return damage;
		}
		float armor = victim.getArmorValue();
		float toughness = (float) victim.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
		float full = CombatRules.getDamageAfterAbsorb(victim, damage, source, armor, toughness);
		float pierced = CombatRules.getDamageAfterAbsorb(victim, damage, source, armor * (1.0F - ARMOR_IGNORED), toughness);
		return full <= 0.0F ? damage : damage * pierced / full;
	}

	/** Ethereal: may dodge any damage. */
	@Override
	public boolean allowDamage(ServerLevel level, Mob vex, DamageSource source, float amount) {
		if (has(vex, PetStat.ETHEREAL) && vex.getRandom().nextFloat() < DODGE_CHANCE) {
			level.sendParticles(ParticleTypes.POOF, vex.getX(), vex.getY(0.5), vex.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
			return false;
		}
		return true;
	}
}
