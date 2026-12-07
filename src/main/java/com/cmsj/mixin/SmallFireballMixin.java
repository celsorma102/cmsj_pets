package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(SmallFireball.class)
public abstract class SmallFireballMixin {
	/** A pet blaze's fireballs never set blocks on fire, like a pet creeper's blast never breaks them. */
	@Redirect(method = "onHitBlock", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
	private boolean cmsj$noFireFromPets(Level level, BlockPos pos, BlockState state) {
		SmallFireball self = (SmallFireball) (Object) this;
		if (self.getOwner() != null && Pets.isPet(self.getOwner())) {
			return false;
		}
		return level.setBlockAndUpdate(pos, state);
	}
}
