package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import static com.cmsj.pet.PetHelpers.has;

/** A pet ghast's fireballs never break blocks or set fires, and Greater fireball makes them bigger. */
@Mixin(LargeFireball.class)
public abstract class LargeFireballMixin {
	@Redirect(method = "explode", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;)V"))
	private void cmsj$petExplosion(Level level, Entity source, double x, double y, double z, float radius, boolean fire,
			Level.ExplosionInteraction interaction) {
		Entity owner = ((LargeFireball) (Object) this).getOwner();
		if (owner instanceof Mob pet && Pets.isPet(pet)) {
			float bigger = has(pet, PetStat.GREATER_FIREBALL) ? radius + 1.0F : radius;
			level.explode(source, x, y, z, bigger, false, Level.ExplosionInteraction.NONE);
			return;
		}
		level.explode(source, x, y, z, radius, fire, interaction);
	}
}
