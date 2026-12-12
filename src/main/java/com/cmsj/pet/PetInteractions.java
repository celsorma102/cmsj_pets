package com.cmsj.pet;

import com.cmsj.item.CollarItem;
import com.cmsj.item.CollarTier;
import com.cmsj.menu.PetMenus;
import com.cmsj.pet.kind.PetKindEvents;
import com.cmsj.pet.kind.PetKinds;
import com.cmsj.pet.kind.PetMounts;
import com.cmsj.pet.kind.PetRiders;
import com.cmsj.pet.level.PetProfiles;
import com.cmsj.pet.roster.PetKeeper;
import com.cmsj.pet.roster.PetRoster;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Bucketable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Right-click interactions with mobs:
 * <ul>
 *     <li>Collar strong enough for a capturable mob (hostile ones at half health or less, see {@link PetConfig}): capture it.</li>
 *     <li>Sneak + empty hand on your pet: open the pet screen.</li>
 *     <li>Food on your hungry pet: feed it.</li>
 * </ul>
 * Runs on both sides; the client only decides whether to send the interaction to the server.
 */
public final class PetInteractions {
	private PetInteractions() {
	}

	public static void init() {
		UseEntityCallback.EVENT.register(PetInteractions::onUseEntity);
	}

	private static InteractionResult onUseEntity(Player player, Level level, InteractionHand hand, Entity entity, EntityHitResult hit) {
		if (player.isSpectator() || !(entity instanceof Mob mob)) {
			return InteractionResult.PASS;
		}
		ItemStack stack = player.getItemInHand(hand);

		if (stack.getItem() instanceof CollarItem && (Pets.isPet(mob) || mob.is(Pets.CAPTURABLE))) {
			if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
				return tryCapture(serverPlayer, serverLevel, stack, mob);
			}
			return InteractionResult.SUCCESS;
		}

		// A pet can't be put in a bucket (axolotl) or sheared into another mob (mooshroom): it would leave the world.
		if (Pets.isPet(mob) && (stack.is(Items.WATER_BUCKET) && mob instanceof Bucketable
				|| stack.is(Items.SHEARS) && mob instanceof MushroomCow)) {
			return InteractionResult.FAIL;
		}

		if (!Pets.isOwnedBy(mob, player)) {
			return InteractionResult.PASS;
		}

		// The owner wants the seat: the pets riding the mount (a skeleton on a skeleton horse) get off.
		if (hand == InteractionHand.MAIN_HAND && stack.isEmpty() && !player.isSecondaryUseActive() && PetMounts.isMountPet(mob)
				&& PetRiders.hasPetRider(mob)) {
			if (!level.isClientSide()) {
				PetRiders.ejectPets(mob);
			}
			return InteractionResult.PASS;
		}

		if (hand == InteractionHand.MAIN_HAND && stack.isEmpty() && player.isSecondaryUseActive()) {
			if (player instanceof ServerPlayer serverPlayer) {
				PetMenus.open(serverPlayer, mob);
			}
			return InteractionResult.SUCCESS;
		}

		if (hand == InteractionHand.MAIN_HAND && stack.isEmpty() && player instanceof ServerPlayer serverPlayer
				&& PetKindEvents.interact(serverPlayer, mob)) {
			return InteractionResult.SUCCESS;
		}

		if (!stack.isEmpty() && player instanceof ServerPlayer serverPlayer && PetKindEvents.useItem(serverPlayer, mob, stack)) {
			return InteractionResult.SUCCESS;
		}

		if (PetHunger.isFood(stack) && Pets.getHunger(mob) < PetData.MAX_HUNGER) {
			if (!level.isClientSide()) {
				PetHunger.feed(mob, player, stack);
			}
			return InteractionResult.SUCCESS;
		}

		// Vanilla would eat the apple to start a cure the pet never finishes (it stays a zombie).
		if (mob instanceof ZombieVillager && stack.is(Items.GOLDEN_APPLE)) {
			return InteractionResult.FAIL;
		}

		return InteractionResult.PASS;
	}

	private static InteractionResult tryCapture(ServerPlayer player, ServerLevel level, ItemStack stack, Mob mob) {
		// A mob at 0 health is still clickable while its death animation plays: a collar then would make a pet
		// that dies a moment later and can never be summoned again.
		if (!mob.isAlive() || mob.isDeadOrDying()) {
			return fail(player, "message.cmsj_pets.capture.dying");
		}
		if (Pets.isPet(mob)) {
			String key = Pets.isOwnedBy(mob, player) ? "message.cmsj_pets.capture.already_yours" : "message.cmsj_pets.capture.has_owner";
			return fail(player, key);
		}
		if (PetKinds.ownedBySomeoneElse(mob, player)) {
			return fail(player, "message.cmsj_pets.capture.has_owner");
		}
		if (PetConfig.disabled(mob.getType())) {
			return fail(player, "message.cmsj_pets.capture.disabled");
		}
		// A village's own golem stays with the village: only golems built by players accept a collar.
		if (mob instanceof IronGolem golem && !golem.isPlayerCreated()) {
			return fail(player, "message.cmsj_pets.capture.village_golem");
		}
		CollarTier needed = PetProfiles.get(mob.getType()).collar();
		if (!((CollarItem) stack.getItem()).tier().captures(needed)) {
			player.sendOverlayMessage(Component.translatable("message.cmsj_pets.capture.weak_collar", mob.getDisplayName(),
					Component.translatable(needed.item().getDescriptionId())));
			return InteractionResult.FAIL;
		}
		PetCategory category = PetCategory.of(mob);
		// Sustenance pets bond only while young, or once tamed by this player (parrots have no young).
		if (category == PetCategory.SUSTENANCE && !mob.isBaby() && !PetCategory.hasNoYoung(mob.getType())
				&& !(mob instanceof TamableAnimal tamable && tamable.isTame() && tamable.isOwnedBy(player))) {
			return fail(player, "message.cmsj_pets.capture.not_baby");
		}
		// Mounts bond only after the vanilla taming (camels and happy ghasts need none).
		if (category == PetCategory.MOUNT && (mob instanceof AbstractHorse horse && !horse.isTamed()
				|| mob instanceof TamableAnimal tamable && !tamable.isTame())) {
			return fail(player, "message.cmsj_pets.capture.not_tamed");
		}
		if (mob instanceof Enemy && mob.getHealth() > mob.getMaxHealth() * PetConfig.get().hostileCaptureHealth()) {
			return fail(player, "message.cmsj_pets.capture.too_strong");
		}
		if (PetRoster.totalCount(player, category) >= category.maxTotal()) {
			player.sendOverlayMessage(Component.translatable("message.cmsj_pets.capture.limit." + category.getSerializedName(), category.maxTotal()));
			return InteractionResult.FAIL;
		}
		// With the world already full of pets of this kind, the new one goes straight to storage.
		boolean store = PetRoster.activeCount(player, category) >= category.maxActive();

		if (mob.isLeashed()) {
			mob.dropLeash();
		}
		Pets.makePet(mob, player);
		stack.consume(1, player);

		level.sendParticles(ParticleTypes.HEART, mob.getX(), mob.getEyeY(), mob.getZ(), 7, 0.4, 0.3, 0.4, 0.0);
		level.playSound(null, mob.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.4F);
		if (store) {
			PetRoster.find(player, mob.getUUID()).ifPresent(record -> PetKeeper.storeNow(player, mob, record));
			player.sendOverlayMessage(Component.translatable("message.cmsj_pets.capture.stored", mob.getDisplayName(), category.maxActive()));
		} else {
			player.sendOverlayMessage(Component.translatable("message.cmsj_pets.capture.success", mob.getDisplayName()));
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	private static InteractionResult fail(Player player, String key) {
		player.sendOverlayMessage(Component.translatable(key));
		return InteractionResult.FAIL;
	}
}
