package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetAbilities;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pet creepers keep the vanilla hiss-and-explode attack, but the blast breaks no blocks,
 * the creeper survives it, and it must wait for a cooldown before swelling again.
 * Radius and cooldown follow the pet's skills; the charge (powered) doubles the radius as in vanilla.
 */
@Mixin(Creeper.class)
public abstract class CreeperMixin extends Monster {
	@Unique
	private static final int PET_EXPLOSION_COOLDOWN = 100;

	@Shadow
	@Final
	private static EntityDataAccessor<Boolean> DATA_IS_IGNITED;

	@Shadow
	private int swell;

	@Shadow
	private int explosionRadius;

	@Unique
	private int cmsj$cooldown;

	protected CreeperMixin(EntityType<? extends Monster> type, Level level) {
		super(type, level);
	}

	@Shadow
	public abstract void setSwellDir(int dir);

	@Inject(method = "tick", at = @At("HEAD"))
	private void cmsj$tickCooldown(CallbackInfo ci) {
		if (cmsj$cooldown > 0) {
			cmsj$cooldown--;
			setSwellDir(-1);
		}
	}

	@Inject(method = "explodeCreeper", at = @At("HEAD"), cancellable = true)
	private void cmsj$petExplosion(CallbackInfo ci) {
		if (!Pets.isPet(this)) {
			return;
		}
		ci.cancel();
		Creeper self = (Creeper) (Object) this;
		if (level() instanceof ServerLevel level) {
			float radius = PetAbilities.blastRadius(self, explosionRadius);
			level.explode(this, getX(), getY(), getZ(), radius, Level.ExplosionInteraction.NONE);
			PetAbilities.afterBlast(self, level, radius);
		}
		swell = 0;
		setSwellDir(-1);
		entityData.set(DATA_IS_IGNITED, false);
		cmsj$cooldown = PetAbilities.blastCooldown(self, PET_EXPLOSION_COOLDOWN);
	}
}
