package com.cmsj.pet.skill;

import com.cmsj.menu.PetMenus;
import com.cmsj.pet.Pets;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

/** Handles the skills screen on the server: only the owner, and only near the pet. */
public final class PetSkillNetworking {
	private static final double MAX_DISTANCE = 16.0;

	private PetSkillNetworking() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(PetSkillPayload.TYPE, PetSkillPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PetStatsPayload.TYPE, PetStatsPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(PetSkillPayload.TYPE, (payload, context) -> handle(context.player(), payload));
	}

	private static void handle(ServerPlayer player, PetSkillPayload payload) {
		Entity entity = player.level().getEntity(payload.entityId());
		if (!(entity instanceof Mob pet) || !pet.isAlive() || !Pets.isOwnedBy(pet, player) || player.isSpectator()
				|| player.distanceToSqr(pet) > MAX_DISTANCE * MAX_DISTANCE) {
			return;
		}
		switch (payload.action()) {
			case LEARN -> {
				if (PetSkills.learn(pet, payload.node()) == PetSkills.LearnResult.LEARNED) {
					player.level().playSound(null, pet.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.7F, 1.4F);
				}
			}
			case RESET -> {
				PetSkills.reset(pet);
				player.level().playSound(null, pet.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.7F, 1.0F);
				player.sendOverlayMessage(Component.translatable("message.cmsj_pets.skills.reset", pet.getDisplayName()));
			}
			case OPEN_STATS -> ServerPlayNetworking.send(player, new PetStatsPayload(pet.getId(), PetStatsReport.build(pet)));
			case OPEN_STATUS -> {
				if (player.isWithinEntityInteractionRange(pet, 4.0)) {
					PetMenus.open(player, pet);
				}
			}
		}
	}
}
