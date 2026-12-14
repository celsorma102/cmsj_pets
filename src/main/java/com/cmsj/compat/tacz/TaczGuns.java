package com.cmsj.compat.tacz;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.api.item.IGun;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;

/** {@link TaczCompat.Guns} against the real TACZ classes. */
final class TaczGuns implements TaczCompat.Guns {
	@Override
	public void register() {
		EntityHurtByGunEvent.PRE.register(event -> {
			if (TaczCompat.enabled() && event.getAttacker() != null) {
				event.setBaseAmount(event.getBaseAmount() * TaczBonus.damage(event.getAttacker()));
			}
		});
	}

	@Override
	public void addGoal(Mob pet, GoalSelector goals) {
		goals.addGoal(1, new TaczGunGoal(pet));
	}

	@Override
	public boolean holdsGun(Mob pet) {
		return TaczGunGoal.holdsGun(pet);
	}

	@Override
	public GunProfile profile(LivingEntity holder) {
		ItemStack stack = holder.getMainHandItem();
		IGun gun = IGun.getIGunOrNull(stack);
		if (gun == null) {
			return GunProfile.RIFLE;
		}
		return TimelessAPI.getCommonGunIndex(gun.getGunId(stack)).map(index -> GunProfile.of(index.getType())).orElse(GunProfile.RIFLE);
	}
}
