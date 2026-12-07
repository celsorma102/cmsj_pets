package com.cmsj.item;

import com.cmsj.pet.roster.PetKeeper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** The Collar: right-click a weakened mob to capture it (see PetInteractions), or the air to open your pets. */
public class CollarItem extends Item {
	private final CollarTier tier;

	public CollarItem(CollarTier tier, Properties properties) {
		super(properties);
		this.tier = tier;
	}

	public CollarTier tier() {
		return tier;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer serverPlayer) {
			PetKeeper.open(serverPlayer);
		}
		return InteractionResult.SUCCESS;
	}
}
