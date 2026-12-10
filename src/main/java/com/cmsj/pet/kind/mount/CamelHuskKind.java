package com.cmsj.pet.kind.mount;

import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetRiders;
import com.cmsj.pet.skill.PetStat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Mob;

import static com.cmsj.pet.PetHelpers.has;

/** Camel husk: dune dash (see the camel mixin), armed pillion and dry hide. */
public final class CamelHuskKind extends MountKind {
	public static final float DUNE_DASH_BONUS = 1.5F;

	public CamelHuskKind() {
		super("camel_husk");
	}

	@Override
	public void tick(ServerLevel level, Mob camel) {
		// Armed pillion: a fighter of the owner rides behind them.
		PetRiders.pillion(level, camel, has(camel, PetStat.ARMED_PILLION), pet -> true);
	}

	/** Dune dash: how much farther a dash of this camel goes from where it stands. */
	public static float dashBonus(Mob camel) {
		return Pets.isPet(camel) && has(camel, PetStat.DUNE_DASH) && camel.getBlockStateOn().is(BlockTags.SAND) ? DUNE_DASH_BONUS : 1.0F;
	}

	/** Dry hide: cacti and fire don't hurt it. */
	@Override
	public boolean allowDamage(ServerLevel level, Mob camel, DamageSource source, float amount) {
		return !(has(camel, PetStat.DRY_HIDE) && (source.is(DamageTypes.CACTUS) || source.is(DamageTypeTags.IS_FIRE)));
	}
}
