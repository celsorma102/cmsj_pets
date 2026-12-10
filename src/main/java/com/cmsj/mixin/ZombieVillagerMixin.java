package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A pet zombie villager is never cured into a villager: the villager would be a new mob, not the owner's pet. */
@Mixin(ZombieVillager.class)
public abstract class ZombieVillagerMixin {
	@Inject(method = "startConverting", at = @At("HEAD"), cancellable = true)
	private void cmsj$petsStayZombies(CallbackInfo ci) {
		if (Pets.isPet((ZombieVillager) (Object) this)) {
			ci.cancel();
		}
	}
}
