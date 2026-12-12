package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Illagers count one another (and witches, vexes, ravagers) as allies, which makes them skip each other as targets
 * and makes evoker fangs pass through them. A pet illager and a wild one are not allies: only its owner's team is.
 */
@Mixin(AbstractIllager.class)
public abstract class AbstractIllagerMixin {
	@Inject(method = "considersEntityAsAlly", at = @At("HEAD"), cancellable = true)
	private void cmsj$petsAreNotIllagerAllies(Entity other, CallbackInfoReturnable<Boolean> cir) {
		Entity self = (Entity) (Object) this;
		if (Pets.isPet(self) || Pets.isPet(other)) {
			cir.setReturnValue(Pets.sameTeam(self, other));
		}
	}
}
