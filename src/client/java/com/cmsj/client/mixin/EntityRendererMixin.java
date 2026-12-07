package com.cmsj.client.mixin;

import com.cmsj.pet.PetData;
import com.cmsj.pet.Pets;
import com.cmsj.pet.skill.PetSkills;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
	/** Pets show their level after the name, coloured by the milestones they reached. Every player with the mod sees it. */
	@Inject(method = "getNameTag(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/network/chat/Component;", at = @At("RETURN"),
			cancellable = true)
	private void cmsj$levelSuffix(Entity entity, CallbackInfoReturnable<@Nullable Component> cir) {
		Component name = cir.getReturnValue();
		PetData data = name == null ? null : Pets.get(entity);
		if (data != null) {
			cir.setReturnValue(name.copy().append(Component.translatable("nametag.cmsj_pets.level", data.level())
					.withStyle(colour(data.level()))));
		}
	}

	private static ChatFormatting colour(int level) {
		return switch (PetSkills.milestonesReached(level)) {
			case 0 -> ChatFormatting.GRAY;
			case 1 -> ChatFormatting.GREEN;
			case 2 -> ChatFormatting.AQUA;
			default -> ChatFormatting.GOLD;
		};
	}
}
