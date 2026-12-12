package com.cmsj.pet.kind.mount;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.kind.PetMounts;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;

/** Happy ghast, the flying base for the whole group: tailwind, cloud dock and ghast guard. */
public final class HappyGhastKind extends MountKind {
	public static final double TAILWIND_BONUS = 0.6;
	public static final int CLOUD_DOCK_TICKS = 200;
	public static final int GHAST_GUARD_COOLDOWN = 60;

	private static final Identifier TAILWIND_ID = Cmsj_pets.id("tailwind");
	/** Ghast -> players riding it last tick (Cloud Dock). */
	private static final Map<UUID, List<Player>> RIDERS = new HashMap<>();

	public HappyGhastKind() {
		super(SkillTrees.HAPPY_GHAST);
	}

	@Override
	public void tick(ServerLevel level, Mob ghast) {
		tailwind(ghast, PetMounts.ownerRiding(ghast) != null && has(ghast, PetStat.TAILWIND));
		cloudDock(ghast);
	}

	/** Tailwind: much faster flight while the owner rides. */
	private static void tailwind(Mob ghast, boolean on) {
		AttributeInstance flying = ghast.getAttribute(Attributes.FLYING_SPEED);
		if (flying == null) {
			return;
		}
		if (on && !flying.hasModifier(TAILWIND_ID)) {
			flying.addTransientModifier(new AttributeModifier(TAILWIND_ID, TAILWIND_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		} else if (!on && flying.hasModifier(TAILWIND_ID)) {
			flying.removeModifier(TAILWIND_ID);
		}
	}

	/** Cloud dock: whoever gets off the ghast floats down. */
	private static void cloudDock(Mob ghast) {
		if (!has(ghast, PetStat.CLOUD_DOCK)) {
			RIDERS.remove(ghast.getUUID());
			return;
		}
		List<Player> now = new ArrayList<>();
		for (Entity passenger : ghast.getPassengers()) {
			if (passenger instanceof Player player) {
				now.add(player);
			}
		}
		for (Player before : RIDERS.getOrDefault(ghast.getUUID(), List.of())) {
			if (!now.contains(before) && before.isAlive()) {
				effect(before, MobEffects.SLOW_FALLING, CLOUD_DOCK_TICKS, 0);
			}
		}
		if (now.isEmpty()) {
			RIDERS.remove(ghast.getUUID());
		} else {
			RIDERS.put(ghast.getUUID(), now);
		}
	}

	/** Ghast guard: attacked, the ghast shoots a fireball back. */
	@Override
	protected void answer(ServerLevel level, Mob ghast, LivingEntity attacker, DamageSource source) {
		if (!PetCooldowns.use(ghast, PetStat.GHAST_GUARD, GHAST_GUARD_COOLDOWN)) {
			return;
		}
		Vec3 from = new Vec3(ghast.getX(), ghast.getY(0.5), ghast.getZ());
		Vec3 direction = new Vec3(attacker.getX(), attacker.getY(0.5), attacker.getZ()).subtract(from).normalize();
		SmallFireball fireball = new SmallFireball(level, ghast, direction);
		fireball.setPos(from.add(direction.scale(ghast.getBbWidth() * 0.6)));
		level.addFreshEntity(fireball);
		level.playSound(null, ghast.blockPosition(), SoundEvents.GHAST_SHOOT, SoundSource.NEUTRAL, 1.0F, 1.2F);
	}
}
