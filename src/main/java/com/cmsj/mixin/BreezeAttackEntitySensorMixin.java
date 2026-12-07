package com.cmsj.mixin;

import com.cmsj.pet.Pets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.BreezeAttackEntitySensor;
import net.minecraft.world.entity.monster.breeze.Breeze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BreezeAttackEntitySensor.class)
public abstract class BreezeAttackEntitySensorMixin {
	/**
	 * The breeze's brain attacks whatever this sensor finds. For a pet, that is the target its owner goals chose
	 * (kept in the mob's target field), never the nearest player.
	 */
	@Inject(method = "doTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/monster/breeze/Breeze;)V", at = @At("TAIL"))
	private void cmsj$petTarget(ServerLevel level, Breeze breeze, CallbackInfo ci) {
		if (!Pets.isPet(breeze)) {
			return;
		}
		LivingEntity target = ((MobAccessor) breeze).cmsj$rawTarget();
		if (target != null && target.isAlive() && !Pets.sameTeam(breeze, target)) {
			breeze.getBrain().setMemory(MemoryModuleType.NEAREST_ATTACKABLE, target);
		} else {
			breeze.getBrain().eraseMemory(MemoryModuleType.NEAREST_ATTACKABLE);
			LivingEntity attacking = breeze.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
			if (attacking != null && (Pets.sameTeam(breeze, attacking) || target == null)) {
				breeze.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
			}
		}
	}
}
