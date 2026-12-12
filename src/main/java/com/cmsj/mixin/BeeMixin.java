package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.combat.BeeKind;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.bee.Bee;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Bee.class)
public abstract class BeeMixin {
	@Shadow
	private int timeSinceSting;

	@Shadow
	public abstract boolean hasStung();

	@Shadow
	private void setHasStung(boolean hasStung) {
	}

	/** A pet bee doesn't die after stinging: the stinger grows back (see {@link BeeKind#stingerRegrown}). */
	@Inject(method = "customServerAiStep", at = @At("HEAD"))
	private void cmsj$petStingerGrowsBack(ServerLevel level, CallbackInfo ci) {
		Bee self = (Bee) (Object) this;
		if (Pets.isPet(self) && hasStung()) {
			timeSinceSting = 0;
			if (BeeKind.stingerRegrown(self)) {
				setHasStung(false);
			}
		}
	}
}
