package com.cmsj.pet.kind.sustenance;

import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Sniffer, the archaeologist: ancient dig, dig buddy and ancient bulk. */
public final class SnifferKind extends SustenanceKind {
	public static final float ANCIENT_BULK_GUARD = 0.25F;

	private static final List<Item> SHERDS = List.of(Items.ARCHER_POTTERY_SHERD, Items.ARMS_UP_POTTERY_SHERD, Items.PRIZE_POTTERY_SHERD,
			Items.SKULL_POTTERY_SHERD, Items.SNORT_POTTERY_SHERD);

	public SnifferKind() {
		super(SkillTrees.SNIFFER);
	}

	@Override
	public ItemStack common(Mob pet) {
		return new ItemStack(pet.getRandom().nextBoolean() ? Items.TORCHFLOWER_SEEDS : Items.PITCHER_POD);
	}

	@Override
	public ItemStack rare(Mob pet) {
		return new ItemStack(Items.SNIFFER_EGG);
	}

	/** Ancient dig: pottery sherds now and then. */
	@Override
	public void extras(ServerLevel level, Mob sniffer, List<ItemStack> items) {
		if (has(sniffer, PetStat.ANCIENT_DIG) && sniffer.getRandom().nextFloat() < EXTRA_CHANCE) {
			items.add(new ItemStack(pick(sniffer, SHERDS)));
			level.playSound(null, sniffer.blockPosition(), SoundEvents.SNIFFER_DIGGING, SoundSource.NEUTRAL, 1.0F, 1.0F);
		}
	}

	/** Dig buddy: Haste for the owner nearby. */
	@Override
	public void tick(ServerLevel level, Mob sniffer) {
		if (time(sniffer) % 40 == 0 && has(sniffer, PetStat.DIG_BUDDY)) {
			ServerPlayer owner = nearOwner(sniffer, aura(sniffer, AURA));
			if (owner != null) {
				ambient(owner, MobEffects.HASTE, 60, 0);
			}
		}
	}

	/** Ancient bulk: the sniffer takes less damage. */
	@Override
	public float modifyDamageTaken(ServerLevel level, Mob sniffer, DamageSource source, float damage) {
		return has(sniffer, PetStat.ANCIENT_BULK) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? damage * (1.0F - ANCIENT_BULK_GUARD) : damage;
	}
}
