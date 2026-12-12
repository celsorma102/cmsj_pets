package com.cmsj.pet.kind.mount;

import com.cmsj.pet.PetDowned;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetMounts;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;

/** Donkey and mule, the pack animal: caravan, deep bags (see {@link PetMounts#bagRows}) and stubborn kick. */
public final class DonkeyKind extends MountKind {
	public static final double CARAVAN_RANGE = 16.0;
	public static final float STUBBORN_KICK_DAMAGE = 4.0F;
	public static final int STUBBORN_KICK_COOLDOWN = 20;

	public DonkeyKind() {
		super(SkillTrees.DONKEY);
	}

	/** Caravan: while the owner rides, the owner's pets around keep up. */
	@Override
	public void tick(ServerLevel level, Mob donkey) {
		ServerPlayer owner = PetMounts.ownerRiding(donkey);
		if (owner == null || (donkey.tickCount + donkey.getId()) % 40 != 0 || !has(donkey, PetStat.CARAVAN)) {
			return;
		}
		for (Mob pet : level.getEntitiesOfClass(Mob.class, donkey.getBoundingBox().inflate(CARAVAN_RANGE),
				pet -> pet != donkey && Pets.isPet(pet) && Pets.isOwnedBy(pet, owner) && !PetDowned.isDowned(pet))) {
			effect(pet, MobEffects.SPEED, 60, 0);
		}
		effect(donkey, MobEffects.SPEED, 60, 0);
	}

	/** Stubborn kick: whoever hits the donkey or its rider up close is kicked away. */
	@Override
	protected void answer(ServerLevel level, Mob donkey, LivingEntity attacker, DamageSource source) {
		if (source.getDirectEntity() != attacker || attacker.distanceToSqr(donkey) >= 25.0
				|| !PetCooldowns.use(donkey, PetStat.STUBBORN_KICK, STUBBORN_KICK_COOLDOWN)) {
			return;
		}
		DamageSource kick = level.damageSources().mobAttack(donkey);
		attacker.hurtServer(level, kick, STUBBORN_KICK_DAMAGE);
		attacker.knockback(1.5, donkey.getX() - attacker.getX(), donkey.getZ() - attacker.getZ(), kick, STUBBORN_KICK_DAMAGE);
		level.playSound(null, donkey.blockPosition(), SoundEvents.DONKEY_ANGRY, SoundSource.NEUTRAL, 1.0F, 1.0F);
	}
}
