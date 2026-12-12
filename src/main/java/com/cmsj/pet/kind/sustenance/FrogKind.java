package com.cmsj.pet.kind.sustenance;

import com.cmsj.pet.skill.PetStat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;

/** Frog, the swamp hopper: swamp forager, frog leap and amphibious. */
public final class FrogKind extends SustenanceKind {
	private static final List<Item> SWAMP_GOODS = List.of(Items.LILY_PAD, Items.MANGROVE_PROPAGULE, Items.MUD, Items.CLAY_BALL);

	public FrogKind() {
		super("frog");
	}

	@Override
	public ItemStack common(Mob pet) {
		return new ItemStack(Items.SLIME_BALL);
	}

	/** The froglight of the frog's own kind: ochre for temperate, pearlescent for warm, verdant for cold. */
	@Override
	public ItemStack rare(Mob pet) {
		String variant = pet instanceof Frog frog ? frog.getVariant().unwrapKey().map(key -> key.identifier().getPath()).orElse("temperate") : "temperate";
		return new ItemStack(switch (variant) {
			case "warm" -> Items.PEARLESCENT_FROGLIGHT;
			case "cold" -> Items.VERDANT_FROGLIGHT;
			default -> Items.OCHRE_FROGLIGHT;
		});
	}

	/** Swamp forager: something from the swamp now and then. */
	@Override
	public void extras(ServerLevel level, Mob frog, List<ItemStack> items) {
		if (has(frog, PetStat.SWAMP_FORAGER) && frog.getRandom().nextFloat() < EXTRA_CHANCE) {
			items.add(new ItemStack(pick(frog, SWAMP_GOODS), 2));
		}
	}

	/** Frog leap: the owner nearby jumps high. */
	@Override
	public void tick(ServerLevel level, Mob frog) {
		if (time(frog) % 20 == 0 && has(frog, PetStat.FROG_LEAP)) {
			ServerPlayer owner = nearOwner(frog, aura(frog, AURA));
			if (owner != null) {
				ambient(owner, MobEffects.JUMP_BOOST, duration(frog, 100), 1);
			}
		}
	}

	/** Amphibious: it takes no fall damage. */
	@Override
	public boolean allowDamage(ServerLevel level, Mob frog, DamageSource source, float amount) {
		return !(has(frog, PetStat.AMPHIBIOUS) && source.is(DamageTypes.FALL));
	}

	/** Amphibious: nor does poison harm it. */
	@Override
	public boolean resists(Mob frog, MobEffectInstance effect) {
		return has(frog, PetStat.AMPHIBIOUS) && effect.getEffect().is(MobEffects.POISON);
	}
}
