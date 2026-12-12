package com.cmsj.pet.kind.combat;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;
import static com.cmsj.pet.PetHelpers.toggleModifier;

/**
 * Zombie villager: villager fury, trade and almost cured. A pet zombie villager is never cured into a villager (see
 * the zombie villager mixin): it would leave the owner.
 */
public final class ZombieVillagerKind implements PetKind {
	public static final float FURY_BONUS = 0.15F;
	public static final double FURY_RANGE = 8.0;
	public static final double SMITH_ARMOR = 4.0;
	public static final int CLERIC_HEAL_EVERY = 60;
	public static final int FARMER_WHEAT_EVERY = 6000;
	public static final int CURED_ABSORPTION_TICKS = 600;
	private static final Identifier SMITH_ID = Cmsj_pets.id("trade_smith");

	@Override
	public SkillTree tree() {
		return SkillTrees.get("zombie_villager");
	}

	/** Trade: smiths wear more armor, clerics heal, farmers grow wheat. */
	@Override
	public void tick(ServerLevel level, Mob pet) {
		if (!(pet instanceof ZombieVillager villager)) {
			return;
		}
		boolean trade = has(villager, PetStat.TRADE);
		Holder<VillagerProfession> profession = villager.getVillagerData().profession();
		boolean smith = profession.is(VillagerProfession.ARMORER) || profession.is(VillagerProfession.WEAPONSMITH)
				|| profession.is(VillagerProfession.TOOLSMITH);
		toggleModifier(villager, Attributes.ARMOR, SMITH_ID, SMITH_ARMOR, AttributeModifier.Operation.ADD_VALUE, trade && smith);
		if (!trade) {
			return;
		}
		if (profession.is(VillagerProfession.CLERIC) && villager.tickCount % CLERIC_HEAL_EVERY == 0
				&& villager.getHealth() < villager.getMaxHealth()) {
			villager.heal(1.0F);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getY(0.8), villager.getZ(), 4, 0.3, 0.3, 0.3, 0.0);
		}
		if (profession.is(VillagerProfession.FARMER) && villager.tickCount % FARMER_WHEAT_EVERY == 0) {
			villager.spawnAtLocation(level, new ItemStack(Items.WHEAT, 2));
		}
	}

	/** Villager fury: hits harder with the owner close by. */
	@Override
	public float modifyDamageDealt(ServerLevel level, Mob villager, LivingEntity victim, DamageSource source, float damage) {
		return has(villager, PetStat.VILLAGER_FURY) && nearOwner(villager, FURY_RANGE) != null ? damage * (1.0F + FURY_BONUS) : damage;
	}

	/**
	 * Almost cured: a golden apple from the owner heals the pet fully and gives Absorption II. Returns false when the
	 * pet doesn't know the skill (the apple is then plain food).
	 */
	@Override
	public boolean useItem(ServerPlayer owner, Mob villager, ItemStack apple) {
		if (!(villager instanceof ZombieVillager) || !apple.is(Items.GOLDEN_APPLE) || !has(villager, PetStat.ALMOST_CURED)) {
			return false;
		}
		if (villager.level() instanceof ServerLevel level) {
			villager.setHealth(villager.getMaxHealth());
			effect(villager, MobEffects.ABSORPTION, CURED_ABSORPTION_TICKS, 1);
			level.sendParticles(ParticleTypes.HEART, villager.getX(), villager.getEyeY(), villager.getZ(), 6, 0.4, 0.3, 0.4, 0.0);
			villager.playSound(SoundEvents.ZOMBIE_VILLAGER_CURE, 1.0F, 1.4F);
			apple.consume(1, owner);
		}
		return true;
	}
}
