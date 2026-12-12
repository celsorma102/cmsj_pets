package com.cmsj.pet.kind.combat;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.kind.PetBrains;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.melee;
import static com.cmsj.pet.PetHelpers.toggleModifier;

/** Hoglin: gore toss, meat feast and thick leather. */
public final class HoglinKind implements PetKind {
	public static final double TOSS_BONUS = 1.5;
	public static final float FEAST_CHANCE = 0.3F;
	public static final float LEATHER_GUARD = 0.15F;
	private static final Identifier LEATHER_ID = Cmsj_pets.id("thick_leather");
	/** Targets hit this tick: the vanilla toss comes right after the hit, so it is raised at the end of the tick. */
	private static final List<LivingEntity> TOSSED = new ArrayList<>();

	@Override
	public SkillTree tree() {
		return SkillTrees.get("hoglin");
	}

	@Override
	public void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (LivingEntity target : TOSSED) {
				Vec3 motion = target.getDeltaMovement();
				if (target.isAlive() && motion.y > 0.0) {
					target.setDeltaMovement(motion.x, motion.y * TOSS_BONUS, motion.z);
					target.syncVelocity = true;
				}
			}
			TOSSED.clear();
		});
	}

	@Override
	public void prepare(Mob pet) {
		if (pet instanceof Hoglin hoglin) {
			hoglin.setImmuneToZombification(true);
		}
	}

	@Override
	public void tick(ServerLevel level, Mob hoglin) {
		PetBrains.sync(hoglin);
		toggleModifier(hoglin, Attributes.KNOCKBACK_RESISTANCE, LEATHER_ID, 1.0, AttributeModifier.Operation.ADD_VALUE,
				has(hoglin, PetStat.THICK_LEATHER));
	}

	/** Gore toss: the target flies higher. */
	@Override
	public void afterHit(ServerLevel level, Mob hoglin, LivingEntity victim, DamageSource source, float damage) {
		if (melee(source) && has(hoglin, PetStat.GORE_TOSS) && victim.isAlive()) {
			TOSSED.add(victim);
		}
	}

	/** Meat feast: its kills may drop a cooked porkchop. */
	@Override
	public void afterKill(ServerLevel level, Mob hoglin, LivingEntity victim, DamageSource source) {
		if (has(hoglin, PetStat.MEAT_FEAST) && hoglin.getRandom().nextFloat() < FEAST_CHANCE) {
			victim.spawnAtLocation(level, new ItemStack(Items.COOKED_PORKCHOP));
		}
	}

	/** Thick leather: melee hurts less. */
	@Override
	public float modifyDamageTaken(ServerLevel level, Mob hoglin, DamageSource source, float damage) {
		return melee(source) && has(hoglin, PetStat.THICK_LEATHER) ? damage * (1.0F - LEATHER_GUARD) : damage;
	}
}
