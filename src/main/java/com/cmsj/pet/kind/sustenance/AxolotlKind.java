package com.cmsj.pet.kind.sustenance;

import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Axolotl, the water healer: pearl diver, tidal blessing and hydrated. */
public final class AxolotlKind extends SustenanceKind {
	private static final List<Item> SEA_TREASURES = List.of(Items.NAUTILUS_SHELL, Items.PRISMARINE_CRYSTALS, Items.SEA_PICKLE, Items.TROPICAL_FISH);

	public AxolotlKind() {
		super(SkillTrees.AXOLOTL);
	}

	@Override
	public ItemStack common(Mob pet) {
		return new ItemStack(Items.CLAY_BALL, 2);
	}

	@Override
	public ItemStack rare(Mob pet) {
		return new ItemStack(Items.GLOW_BERRIES, 3);
	}

	/** Pearl diver: sea treasures now and then. */
	@Override
	public void extras(ServerLevel level, Mob axolotl, List<ItemStack> items) {
		if (has(axolotl, PetStat.PEARL_DIVER) && axolotl.getRandom().nextFloat() < EXTRA_CHANCE) {
			items.add(new ItemStack(pick(axolotl, SEA_TREASURES)));
		}
	}

	@Override
	public void tick(ServerLevel level, Mob pet) {
		if (time(pet) % 20 != 0) {
			return;
		}
		// Tidal blessing: the owner in the water nearby breathes, swims and heals.
		if (has(pet, PetStat.TIDAL_BLESSING)) {
			ServerPlayer owner = nearOwner(pet, aura(pet, AURA));
			if (owner != null && owner.isInWater()) {
				ambient(owner, MobEffects.WATER_BREATHING, 100, 0);
				ambient(owner, MobEffects.DOLPHINS_GRACE, 100, 0);
				ambient(owner, MobEffects.REGENERATION, 60, 0);
			}
		}
		// Hydrated: never dries out on land.
		if (pet instanceof Axolotl axolotl && has(pet, PetStat.HYDRATED)) {
			axolotl.rehydrate();
		}
	}
}
