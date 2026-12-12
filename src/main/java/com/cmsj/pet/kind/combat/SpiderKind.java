package com.cmsj.pet.kind.combat;

import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.skill.PetCooldowns;
import com.cmsj.pet.skill.PetStat;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.cmsj.pet.PetHelpers.effect;
import static com.cmsj.pet.PetHelpers.has;

/** Spider: ambush, web and cocoon. */
public final class SpiderKind implements PetKind {
	public static final int WEB_COOLDOWN = 160;
	public static final int WEB_TICKS = 80;
	public static final int COCOON_COOLDOWN = 1200;

	/** Victim -> spiders that already ambushed it. */
	private static final Map<UUID, Set<UUID>> AMBUSHED = new HashMap<>();
	private static final List<Web> WEBS = new ArrayList<>();

	private record Web(ServerLevel level, BlockPos pos, long until) {
		void remove() {
			if (level.getBlockState(pos).is(Blocks.COBWEB)) {
				level.removeBlock(pos, false);
			}
		}
	}

	@Override
	public SkillTree tree() {
		return SkillTrees.get("spider");
	}

	@Override
	public void init() {
		ServerTickEvents.END_SERVER_TICK.register(SpiderKind::tickWorld);
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> AMBUSHED.remove(victim.getUUID()));
		// No web of a pet stays in the world.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			WEBS.forEach(Web::remove);
			WEBS.clear();
		});
	}

	private static void tickWorld(MinecraftServer server) {
		Iterator<Web> iterator = WEBS.iterator();
		while (iterator.hasNext()) {
			Web web = iterator.next();
			if (web.level().getGameTime() >= web.until()) {
				web.remove();
				iterator.remove();
			}
		}
		if (server.getTickCount() % 6000 == 0) {
			AMBUSHED.clear();
		}
	}

	/** Ambush: the spider's first hit on each victim deals double damage. */
	@Override
	public float modifyDamageDealt(ServerLevel level, Mob spider, LivingEntity victim, DamageSource source, float damage) {
		if (has(spider, PetStat.AMBUSH) && AMBUSHED.computeIfAbsent(victim.getUUID(), id -> new HashSet<>()).add(spider.getUUID())) {
			level.sendParticles(ParticleTypes.SQUID_INK, victim.getX(), victim.getY(0.6), victim.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
			return damage * 2.0F;
		}
		return damage;
	}

	/** Web: a bite leaves a cobweb at the victim's feet for a while. */
	@Override
	public void afterHit(ServerLevel level, Mob spider, LivingEntity victim, DamageSource source, float damage) {
		if (source.getDirectEntity() != spider || !victim.isAlive() || !PetCooldowns.use(spider, PetStat.WEB, WEB_COOLDOWN)) {
			return;
		}
		BlockPos pos = victim.blockPosition();
		if (level.isEmptyBlock(pos)) {
			level.setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState());
			WEBS.add(new Web(level, pos, level.getGameTime() + WEB_TICKS));
		}
	}

	/** Cocoon: low on health, the spider wraps itself up and heals. */
	@Override
	public void afterHurt(ServerLevel level, Mob spider, DamageSource source, float damage) {
		if (spider.getHealth() / spider.getMaxHealth() < 0.3F && PetCooldowns.use(spider, PetStat.COCOON, COCOON_COOLDOWN)) {
			effect(spider, MobEffects.RESISTANCE, 60, 3);
			spider.heal(4.0F);
			level.sendParticles(ParticleTypes.ITEM_COBWEB, spider.getX(), spider.getY(0.5), spider.getZ(), 30, 0.4, 0.4, 0.4, 0.05);
		}
	}
}
