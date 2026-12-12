package com.cmsj.mixin;

import com.cmsj.pet.kind.combat.VexKind;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Vex;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Without Phase, a pet vex bumps into walls instead of flying through them. Runs on both sides (pet data is synced). */
@Mixin(Vex.class)
public abstract class VexMixin {
	@Redirect(method = "tick", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/monster/Vex;noPhysics:Z",
			opcode = Opcodes.PUTFIELD, ordinal = 0))
	private void cmsj$phase(Vex vex, boolean noPhysics) {
		((Entity) vex).noPhysics = noPhysics && VexKind.phases(vex);
	}
}
