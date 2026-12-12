package com.cmsj.pet.kind.mount;

import com.cmsj.pet.PetData;
import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.Equippable;

import static com.cmsj.pet.PetHelpers.has;

/** Llama, the trekking companion: trek, spit guard and thick wool. */
public final class LlamaKind extends MountKind {
	public static final double SPIT_GUARD_RANGE = 10.0;
	public static final int SPIT_GUARD_COOLDOWN = 40;
	public static final float THICK_WOOL_GUARD = 0.5F;

	public LlamaKind() {
		super(SkillTrees.LLAMA);
	}

	@Override
	public void tick(ServerLevel level, Mob pet) {
		if (!(pet instanceof Llama llama)) {
			return;
		}
		trek(llama);
		if ((llama.tickCount + llama.getId()) % 20 == 0) {
			spitGuard(level, llama);
		}
	}

	/** Trek: the llama wears a hidden saddle, so its owner can steer it. */
	private static void trek(Llama llama) {
		boolean trek = has(llama, PetStat.TREK);
		ItemStack saddle = llama.getItemBySlot(EquipmentSlot.SADDLE);
		if (trek && saddle.isEmpty()) {
			// Vanilla saddles only fit horses, camels, pigs and striders: this one fits any mob.
			ItemStack hidden = new ItemStack(Items.SADDLE);
			hidden.set(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.SADDLE).build());
			llama.setItemSlot(EquipmentSlot.SADDLE, hidden);
			llama.setDropChance(EquipmentSlot.SADDLE, 0.0F);
		} else if (!trek && !saddle.isEmpty()) {
			llama.setItemSlot(EquipmentSlot.SADDLE, ItemStack.EMPTY);
		}
	}

	/** Spit guard: the llama spits at monsters that go for it or its owner. */
	private static void spitGuard(ServerLevel level, Llama llama) {
		PetData data = Pets.get(llama);
		if (data == null || !has(llama, PetStat.SPIT_GUARD) || !PetCooldowns.ready(llama, PetStat.SPIT_GUARD)) {
			return;
		}
		level.getEntitiesOfClass(Mob.class, llama.getBoundingBox().inflate(SPIT_GUARD_RANGE),
						mob -> mob instanceof Enemy && mob.isAlive() && mob.getTarget() != null
								&& (mob.getTarget() == llama || data.owner().equals(mob.getTarget().getUUID())))
				.stream().findFirst().ifPresent(enemy -> spit(llama, enemy));
	}

	private static void spit(Llama llama, LivingEntity target) {
		if (PetCooldowns.use(llama, PetStat.SPIT_GUARD, SPIT_GUARD_COOLDOWN)) {
			llama.performRangedAttack(target, 1.0F);
		}
	}

	/** Spit guard: it also spits back at whoever hits it or its rider. */
	@Override
	protected void answer(ServerLevel level, Mob mount, LivingEntity attacker, DamageSource source) {
		if (mount instanceof Llama llama && has(llama, PetStat.SPIT_GUARD)) {
			spit(llama, attacker);
		}
	}

	/** Thick wool: falls and projectiles hurt the llama and its rider half as much. */
	@Override
	protected float guard(ServerLevel level, Mob llama, boolean mountHit, DamageSource source, float damage) {
		return has(llama, PetStat.THICK_WOOL) && (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_PROJECTILE))
				? damage * (1.0F - THICK_WOOL_GUARD) : damage;
	}
}
