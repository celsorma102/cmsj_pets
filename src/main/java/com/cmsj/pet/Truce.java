package com.cmsj.pet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.UUID;

/**
 * A just-released mob leaves its former owner alone until {@code until} (game time),
 * unless the owner hits it first.
 */
public record Truce(UUID player, long until) {
	/** Ten seconds. */
	public static final int DURATION = 200;

	public static final Codec<Truce> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			UUIDUtil.CODEC.fieldOf("player").forGetter(Truce::player),
			Codec.LONG.fieldOf("until").forGetter(Truce::until)
	).apply(instance, Truce::new));

	public static void start(Mob mob, UUID player) {
		mob.setAttached(PetAttachments.TRUCE, new Truce(player, mob.level().getGameTime() + DURATION));
	}

	/** True while {@code mob} must not attack {@code target}. Clears the truce once it is over. */
	public static boolean protects(Mob mob, LivingEntity target) {
		Truce truce = mob.getAttached(PetAttachments.TRUCE);
		if (truce == null) {
			return false;
		}
		boolean provoked = mob.getLastHurtByMob() != null && mob.getLastHurtByMob().getUUID().equals(truce.player());
		if (provoked || mob.level().getGameTime() >= truce.until()) {
			if (!mob.level().isClientSide()) {
				mob.removeAttached(PetAttachments.TRUCE);
			}
			return false;
		}
		return target.getUUID().equals(truce.player());
	}
}
