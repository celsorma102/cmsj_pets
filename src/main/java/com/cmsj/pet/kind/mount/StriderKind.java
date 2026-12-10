package com.cmsj.pet.kind.mount;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetMounts;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.toggleModifier;

/** Strider: lava walker (steering in the strider mixin), heat shield and thermal skin (strider mixin). */
public final class StriderKind extends MountKind {
	public static final double LAVA_BONUS = 0.3;
	private static final Identifier LAVA_WALKER_ID = Cmsj_pets.id("lava_walker");

	public StriderKind() {
		super("strider");
	}

	@Override
	public void tick(ServerLevel level, Mob strider) {
		toggleModifier(strider, Attributes.MOVEMENT_SPEED, LAVA_WALKER_ID, LAVA_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_BASE,
				strider.isInLava() && has(strider, PetStat.LAVA_WALKER));
		// Heat shield: the rider doesn't burn.
		ServerPlayer owner = PetMounts.ownerRiding(strider);
		if (owner != null && strider.tickCount % 20 == 0 && has(strider, PetStat.HEAT_SHIELD)) {
			effect(owner, MobEffects.FIRE_RESISTANCE, 60, 0);
			owner.clearFire();
		}
	}

	/** Lava walker: its owner steers it without a warped fungus on a stick. */
	public static boolean steeredByHand(Mob strider, Player rider) {
		return Pets.isOwnedBy(strider, rider) && has(strider, PetStat.LAVA_WALKER);
	}

	/** Thermal skin: never cold (slow and shaking) out of lava. */
	public static boolean neverCold(Mob strider) {
		return Pets.isPet(strider) && has(strider, PetStat.THERMAL_SKIN);
	}

	/** Heat shield: fire doesn't hurt its rider. */
	@Override
	protected float guard(ServerLevel level, Mob strider, boolean mountHit, DamageSource source, float damage) {
		return !mountHit && source.is(DamageTypeTags.IS_FIRE) && has(strider, PetStat.HEAT_SHIELD) ? 0.0F : damage;
	}
}
