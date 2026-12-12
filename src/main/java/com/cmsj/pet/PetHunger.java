package com.cmsj.pet;

import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

/**
 * Pet hunger, 0 to 20 like the player's food bar.
 * <ul>
 *     <li>Drains 1 point per minute.</li>
 *     <li>At 15 or more, the pet regenerates 1 health every 5 seconds.</li>
 *     <li>At 0, the pet gets Weakness until it is fed.</li>
 *     <li>Any food the player can eat feeds the pet by its nutrition value.</li>
 * </ul>
 */
public final class PetHunger {
	private static final int DRAIN_INTERVAL = 9200;
	private static final int REGEN_INTERVAL = 100;
	private static final float REGEN_THRESHOLD = 15.0F;
	private static final int STARVING_EFFECT_TICKS = 120;

	private PetHunger() {
	}

	/** Called every server tick for every pet. */
	public static void tick(Mob pet) {
		if (!pet.isAlive()) {
			return;
		}
		float hunger = Pets.getHunger(pet);
		int age = pet.tickCount;

		// Mummified (husk) halves the drain, like one more rank of tireless at 100%.
		float slower = PetSkills.stat(pet, PetStat.TIRELESS) + (PetHelpers.has(pet, PetStat.MUMMIFIED) ? 1.0F : 0.0F);
		int drain = Math.round(DRAIN_INTERVAL * (1.0F + slower));
		if (age % drain == 0 && hunger > 0.0F) {
			hunger -= 1.0F;
			Pets.setHunger(pet, Math.max(0.0F, hunger));
		}
		if (age % REGEN_INTERVAL == 0) {
			if (hunger >= REGEN_THRESHOLD && pet.getHealth() < pet.getMaxHealth()) {
				pet.heal(1.0F);
			} else if (hunger <= 0.0F) {
				pet.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, STARVING_EFFECT_TICKS, 0, false, true));
			}
		}
	}

	public static boolean isFood(ItemStack stack) {
		return stack.has(DataComponents.FOOD);
	}

	/** Feeds the pet with one item from the stack. Returns false when the pet is already full. */
	public static boolean feed(Mob pet, Player player, ItemStack stack) {
		FoodProperties food = stack.get(DataComponents.FOOD);
		float hunger = Pets.getHunger(pet);
		if (food == null || hunger >= PetData.MAX_HUNGER) {
			return false;
		}
		Pets.setHunger(pet, hunger + food.nutrition());
		if (pet.level() instanceof ServerLevel level) {
			level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack.getItem()), pet.getX(), pet.getEyeY(), pet.getZ(), 8, 0.2, 0.2, 0.2, 0.05);
			pet.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 1.0F);
		}
		stack.consume(1, player);
		return true;
	}
}
