package com.cmsj.pet.kind.combat;

import com.cmsj.pet.kind.PetBrains;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.melee;

/** Piglin: golden edge, barter and golden gleam. Also the brain bridge every piglin-like pet uses. */
public class PiglinKind implements PetKind {
	public static final float GOLDEN_EDGE_BONUS = 3.0F;
	public static final int BARTER_COOLDOWN = 600;
	public static final float GLEAM_PER_PIECE = 0.05F;

	private final String treeId;

	public PiglinKind() {
		this("piglin");
	}

	protected PiglinKind(String treeId) {
		this.treeId = treeId;
	}

	@Override
	public SkillTree tree() {
		return SkillTrees.get(treeId);
	}

	/** Pets never turn into zombies outside the Nether. */
	@Override
	public void prepare(Mob pet) {
		if (pet instanceof AbstractPiglin piglin) {
			piglin.setImmuneToZombification(true);
		}
	}

	@Override
	public void tick(ServerLevel level, Mob pet) {
		PetBrains.sync(pet);
		// Golden edge: golden weapons never wear out.
		if (pet.tickCount % 20 == 0 && has(pet, PetStat.GOLDEN_EDGE)) {
			ItemStack weapon = pet.getMainHandItem();
			if (golden(weapon) && weapon.isDamaged()) {
				weapon.setDamageValue(0);
			}
		}
	}

	public static boolean golden(ItemStack weapon) {
		return weapon.is(Items.GOLDEN_SWORD) || weapon.is(Items.GOLDEN_AXE) || weapon.is(Items.GOLDEN_SPEAR);
	}

	/** Golden edge: golden weapons hit harder. */
	@Override
	public float modifyDamageDealt(ServerLevel level, Mob pet, LivingEntity victim, DamageSource source, float damage) {
		return melee(source) && has(pet, PetStat.GOLDEN_EDGE) && golden(pet.getMainHandItem()) ? damage + GOLDEN_EDGE_BONUS : damage;
	}

	/** Golden gleam: each piece of golden armor takes some damage off. */
	@Override
	public float modifyDamageTaken(ServerLevel level, Mob pet, DamageSource source, float damage) {
		if (!has(pet, PetStat.GOLDEN_GLEAM)) {
			return damage;
		}
		int pieces = 0;
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			if (pet.getItemBySlot(slot).is(ItemTags.PIGLIN_SAFE_ARMOR)) {
				pieces++;
			}
		}
		return damage * (1.0F - GLEAM_PER_PIECE * pieces);
	}

	/** Barter: a gold ingot from the owner becomes vanilla barter loot, straight to the owner. */
	@Override
	public boolean useItem(ServerPlayer owner, Mob pet, ItemStack stack) {
		if (!stack.is(Items.GOLD_INGOT) || !(pet.level() instanceof ServerLevel level) || !PetCooldowns.use(pet, PetStat.BARTER, BARTER_COOLDOWN)) {
			return false;
		}
		stack.consume(1, owner);
		LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, pet).create(LootContextParamSets.PIGLIN_BARTER);
		for (ItemStack loot : level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.PIGLIN_BARTERING).getRandomItems(params)) {
			if (!owner.getInventory().add(loot)) {
				owner.spawnAtLocation(level, loot);
			}
		}
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pet.getX(), pet.getEyeY(), pet.getZ(), 8, 0.3, 0.3, 0.3, 0.0);
		pet.playSound(SoundEvents.PIGLIN_ADMIRING_ITEM, 1.0F, 1.0F);
		return true;
	}
}
