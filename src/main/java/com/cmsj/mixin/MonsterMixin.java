package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Monster.class)
public abstract class MonsterMixin {
	/** A hostile pet nearby doesn't stop the player from sleeping. */
	@Inject(method = "isPreventingPlayerRest", at = @At("HEAD"), cancellable = true)
	private void cmsj$petsLetPlayersSleep(ServerLevel level, Player player, CallbackInfoReturnable<Boolean> cir) {
		if (Pets.isPet((Monster) (Object) this)) {
			cir.setReturnValue(false);
		}
	}
}
