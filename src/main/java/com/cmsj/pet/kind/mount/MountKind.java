package com.cmsj.pet.kind.mount;

import com.cmsj.pet.Pets;
import com.cmsj.pet.kind.PetKind;
import com.cmsj.pet.kind.PetMounts;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.Nullable;

/**
 * A mount: the mount and the owner riding it are guarded as one, so its guards and its answers to an attack work
 * for both. What all mounts share (saddlebags, rider guards…) is in {@link PetMounts}.
 */
public abstract class MountKind implements PetKind {
	/** Id of the tree in the data packs, see {@link SkillTrees}. */
	private final String treeId;

	protected MountKind(String treeId) {
		this.treeId = treeId;
	}

	@Override
	public final SkillTree tree() {
		return SkillTrees.get(treeId);
	}

	/** Damage to the mount or to the owner riding it ({@code mountHit} tells which), before it is applied. */
	protected float guard(ServerLevel level, Mob mount, boolean mountHit, DamageSource source, float damage) {
		return damage;
	}

	/** The mount or the owner riding it was hurt by {@code attacker}, alive and not on their side. */
	protected void answer(ServerLevel level, Mob mount, LivingEntity attacker, DamageSource source) {
	}

	@Override
	public final float modifyDamageTaken(ServerLevel level, Mob mount, DamageSource source, float damage) {
		return damage > 0.0F ? guard(level, mount, true, source, damage) : damage;
	}

	@Override
	public final float modifyOwnerDamage(ServerLevel level, Mob mount, ServerPlayer owner, DamageSource source, float damage) {
		return damage > 0.0F && owner.getVehicle() == mount ? guard(level, mount, false, source, damage) : damage;
	}

	@Override
	public final void afterHurt(ServerLevel level, Mob mount, DamageSource source, float damage) {
		LivingEntity attacker = attacker(mount, source);
		if (attacker != null) {
			answer(level, mount, attacker, source);
		}
	}

	@Override
	public final void afterOwnerHurt(ServerLevel level, Mob mount, ServerPlayer owner, DamageSource source, float damage) {
		LivingEntity attacker = attacker(mount, source);
		if (owner.getVehicle() == mount && attacker != null) {
			answer(level, mount, attacker, source);
		}
	}

	private static @Nullable LivingEntity attacker(Mob mount, DamageSource source) {
		return source.getEntity() instanceof LivingEntity attacker && attacker != mount && !Pets.sameTeam(mount, attacker)
				&& attacker.isAlive() ? attacker : null;
	}
}
