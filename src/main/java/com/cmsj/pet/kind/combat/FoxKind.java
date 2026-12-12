package com.cmsj.pet.kind.combat;

import com.cmsj.mixin.FoxAccessor;
import com.cmsj.pet.PetData;
import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.kind.PetKinds;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetSkills;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;
import static com.cmsj.pet.PetHelpers.nearOwner;

/**
 * Fox: lucky find, trickster and plunder. A pet fox trusts its owner (vanilla foxes run from players) and brings the
 * items it finds to the owner.
 */
public final class FoxKind implements PetKind {
	/** Foxes pick up items this far away (more with Forager). */
	public static final double COLLECT_RADIUS = 4.0;
	public static final int LUCKY_COOLDOWN = 1200;
	public static final int TRICKSTER_COOLDOWN = 400;

	private static final List<Item> TREASURES = List.of(Items.GOLD_NUGGET, Items.IRON_NUGGET, Items.EMERALD, Items.BONE, Items.FLINT,
			Items.STRING, Items.AMETHYST_SHARD, Items.LAPIS_LAZULI, Items.REDSTONE, Items.COAL);

	@Override
	public SkillTree tree() {
		return SkillTrees.get("fox");
	}

	@Override
	public void prepare(Mob fox) {
		PetData data = Pets.get(fox);
		if (fox instanceof Fox vanilla && data != null) {
			((FoxAccessor) vanilla).cmsj$trust(EntityReference.of(data.owner()));
		}
	}

	@Override
	public void tick(ServerLevel level, Mob fox) {
		if (fox.tickCount % 10 == 0) {
			collectItems(level, fox);
		}
		if (has(fox, PetStat.LUCKY_FIND) && PetCooldowns.ready(fox, PetStat.LUCKY_FIND) && nearOwner(fox, 16.0) != null) {
			luckyFind(level, fox);
		}
	}

	/** Foxes bring nearby items to their owner, like a retriever. */
	private static void collectItems(ServerLevel level, Mob fox) {
		ServerPlayer owner = nearOwner(fox, 32.0);
		if (owner == null) {
			return;
		}
		double radius = COLLECT_RADIUS + PetSkills.stat(fox, PetStat.COLLECT_RADIUS);
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, fox.getBoundingBox().inflate(radius),
				item -> item.isAlive() && !item.hasPickUpDelay())) {
			PetKinds.giveTo(owner, item);
		}
	}

	/** Lucky find: now and then the fox digs up a small treasure. */
	private static void luckyFind(ServerLevel level, Mob fox) {
		PetCooldowns.start(fox, PetStat.LUCKY_FIND, LUCKY_COOLDOWN);
		Item item = TREASURES.get(fox.getRandom().nextInt(TREASURES.size()));
		int count = item == Items.EMERALD ? 1 : 1 + fox.getRandom().nextInt(3);
		ItemEntity found = fox.spawnAtLocation(level, new ItemStack(item, count));
		if (found != null) {
			found.setNoPickUpDelay();
		}
		level.playSound(null, fox.blockPosition(), SoundEvents.FOX_SNIFF, SoundSource.NEUTRAL, 1.0F, 1.0F);
	}

	/** Trickster: hit, the fox vanishes and every mob after it loses track. */
	@Override
	public void afterHurt(ServerLevel level, Mob fox, DamageSource source, float damage) {
		if (!(source.getEntity() instanceof LivingEntity hitter) || hitter == fox || Pets.sameTeam(fox, hitter)
				|| !PetCooldowns.use(fox, PetStat.TRICKSTER, TRICKSTER_COOLDOWN)) {
			return;
		}
		effect(fox, MobEffects.INVISIBILITY, 60, 0);
		effect(fox, MobEffects.SPEED, 60, 1);
		for (Mob mob : level.getEntitiesOfClass(Mob.class, fox.getBoundingBox().inflate(16.0), mob -> mob.getTarget() == fox)) {
			mob.setTarget(null);
		}
		level.sendParticles(ParticleTypes.LARGE_SMOKE, fox.getX(), fox.getY(0.5), fox.getZ(), 15, 0.3, 0.3, 0.3, 0.02);
	}

	/** Plunder: the fox's victims drop their loot twice. */
	@Override
	public boolean doublesLoot(ServerLevel level, Mob fox, LivingEntity victim, DamageSource source) {
		return has(fox, PetStat.PLUNDER);
	}
}
