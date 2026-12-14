package com.cmsj.compat.tacz;

import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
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
}
