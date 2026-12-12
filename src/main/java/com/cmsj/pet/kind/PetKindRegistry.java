package com.cmsj.pet.kind;

import com.cmsj.pet.kind.combat.AllayKind;
import com.cmsj.pet.kind.combat.BeeKind;
import com.cmsj.pet.kind.combat.BlazeKind;
import com.cmsj.pet.kind.combat.BoggedKind;
import com.cmsj.pet.kind.combat.BreezeKind;
import com.cmsj.pet.kind.combat.CaveSpiderKind;
import com.cmsj.pet.kind.combat.DrownedKind;
import com.cmsj.pet.kind.combat.EndermanKind;
import com.cmsj.pet.kind.combat.EvokerKind;
import com.cmsj.pet.kind.combat.FoxKind;
import com.cmsj.pet.kind.combat.GhastKind;
import com.cmsj.pet.kind.combat.HoglinKind;
import com.cmsj.pet.kind.combat.HuskKind;
import com.cmsj.pet.kind.combat.IronGolemKind;
import com.cmsj.pet.kind.combat.MagmaCubeKind;
import com.cmsj.pet.kind.combat.ParchedKind;
import com.cmsj.pet.kind.combat.PiglinBruteKind;
import com.cmsj.pet.kind.combat.PiglinKind;
import com.cmsj.pet.kind.combat.PillagerKind;
import com.cmsj.pet.kind.combat.PolarBearKind;
import com.cmsj.pet.kind.combat.RavagerKind;
import com.cmsj.pet.kind.combat.SlimeKind;
import com.cmsj.pet.kind.combat.SnowGolemKind;
import com.cmsj.pet.kind.combat.SpiderKind;
import com.cmsj.pet.kind.combat.StrayKind;
import com.cmsj.pet.kind.combat.VexKind;
import com.cmsj.pet.kind.combat.VindicatorKind;
import com.cmsj.pet.kind.combat.WitchKind;
import com.cmsj.pet.kind.combat.WitherSkeletonKind;
import com.cmsj.pet.kind.combat.WolfKind;
import com.cmsj.pet.kind.combat.ZoglinKind;
import com.cmsj.pet.kind.combat.ZombieKind;
import com.cmsj.pet.kind.combat.ZombieVillagerKind;
import com.cmsj.pet.kind.combat.ZombifiedPiglinKind;
import com.cmsj.pet.kind.mount.CamelHuskKind;
import com.cmsj.pet.kind.mount.CamelKind;
import com.cmsj.pet.kind.mount.DonkeyKind;
import com.cmsj.pet.kind.mount.HappyGhastKind;
import com.cmsj.pet.kind.mount.HorseKind;
import com.cmsj.pet.kind.mount.LlamaKind;
import com.cmsj.pet.kind.mount.NautilusKind;
import com.cmsj.pet.kind.mount.SkeletonHorseKind;
import com.cmsj.pet.kind.mount.StriderKind;
import com.cmsj.pet.kind.mount.TraderLlamaKind;
import com.cmsj.pet.kind.mount.ZombieHorseKind;
import com.cmsj.pet.kind.mount.ZombieNautilusKind;
import com.cmsj.pet.kind.sustenance.ArmadilloKind;
import com.cmsj.pet.kind.sustenance.AxolotlKind;
import com.cmsj.pet.kind.sustenance.BatKind;
import com.cmsj.pet.kind.sustenance.CatKind;
import com.cmsj.pet.kind.sustenance.ChickenKind;
import com.cmsj.pet.kind.sustenance.CowKind;
import com.cmsj.pet.kind.sustenance.FrogKind;
import com.cmsj.pet.kind.sustenance.GoatKind;
import com.cmsj.pet.kind.sustenance.MooshroomKind;
import com.cmsj.pet.kind.sustenance.OcelotKind;
import com.cmsj.pet.kind.sustenance.PandaKind;
import com.cmsj.pet.kind.sustenance.ParrotKind;
import com.cmsj.pet.kind.sustenance.PigKind;
import com.cmsj.pet.kind.sustenance.RabbitKind;
import com.cmsj.pet.kind.sustenance.SheepKind;
import com.cmsj.pet.kind.sustenance.SnifferKind;
import com.cmsj.pet.kind.sustenance.TurtleKind;
import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Which {@link PetKind} each entity type is. Adding a pet mob is one line here (plus its data files and texts). */
public final class PetKindRegistry {
	private static final Map<EntityType<?>, PetKind> BY_TYPE = new HashMap<>();
	private static final List<PetKind> KINDS = new ArrayList<>();

	private PetKindRegistry() {
	}

	/** Every pet kind of the mod. */
	public static void init() {
		// Combat
		register(new TreeKind("skeleton"), EntityTypes.SKELETON);
		register(new TreeKind("creeper"), EntityTypes.CREEPER);
		register(new WolfKind(), EntityTypes.WOLF);
		register(new ZombieKind(), EntityTypes.ZOMBIE);
		register(new SpiderKind(), EntityTypes.SPIDER);
		register(new BlazeKind(), EntityTypes.BLAZE);
		register(new BreezeKind(), EntityTypes.BREEZE);
		register(new WitchKind(), EntityTypes.WITCH);
		register(new BeeKind(), EntityTypes.BEE);
		register(new FoxKind(), EntityTypes.FOX);
		register(new AllayKind(), EntityTypes.ALLAY);
		register(new PolarBearKind(), EntityTypes.POLAR_BEAR);
		register(new EndermanKind(), EntityTypes.ENDERMAN);
		register(new SlimeKind(), EntityTypes.SLIME);
		register(new EvokerKind(), EntityTypes.EVOKER);
		register(new IronGolemKind(), EntityTypes.IRON_GOLEM);
		register(new SnowGolemKind(), EntityTypes.SNOW_GOLEM);
		register(new CaveSpiderKind(), EntityTypes.CAVE_SPIDER);
		register(new WitherSkeletonKind(), EntityTypes.WITHER_SKELETON);
		register(new HuskKind(), EntityTypes.HUSK);
		register(new DrownedKind(), EntityTypes.DROWNED);
		register(new ZombieVillagerKind(), EntityTypes.ZOMBIE_VILLAGER);
		register(new StrayKind(), EntityTypes.STRAY);
		register(new BoggedKind(), EntityTypes.BOGGED);
		register(new ParchedKind(), EntityTypes.PARCHED);
		register(new MagmaCubeKind(), EntityTypes.MAGMA_CUBE);
		// Sustenance
		register(new CowKind(), EntityTypes.COW);
		register(new ChickenKind(), EntityTypes.CHICKEN);
		register(new SheepKind(), EntityTypes.SHEEP);
		register(new PigKind(), EntityTypes.PIG);
		register(new RabbitKind(), EntityTypes.RABBIT);
		register(new GoatKind(), EntityTypes.GOAT);
		register(new SnifferKind(), EntityTypes.SNIFFER);
		register(new CatKind(), EntityTypes.CAT);
		register(new AxolotlKind(), EntityTypes.AXOLOTL);
		register(new ArmadilloKind(), EntityTypes.ARMADILLO);
		register(new MooshroomKind(), EntityTypes.MOOSHROOM);
		register(new ParrotKind(), EntityTypes.PARROT);
		register(new OcelotKind(), EntityTypes.OCELOT);
		register(new PandaKind(), EntityTypes.PANDA);
		register(new FrogKind(), EntityTypes.FROG);
		register(new TurtleKind(), EntityTypes.TURTLE);
		register(new BatKind(), EntityTypes.BAT);
		// Mounts
		register(new HorseKind(), EntityTypes.HORSE);
		register(new DonkeyKind(), EntityTypes.DONKEY, EntityTypes.MULE);
		register(new LlamaKind(), EntityTypes.LLAMA);
		register(new CamelKind(), EntityTypes.CAMEL);
		register(new HappyGhastKind(), EntityTypes.HAPPY_GHAST);
		register(new PiglinKind(), EntityTypes.PIGLIN);
		register(new PiglinBruteKind(), EntityTypes.PIGLIN_BRUTE);
		register(new ZombifiedPiglinKind(), EntityTypes.ZOMBIFIED_PIGLIN);
		register(new HoglinKind(), EntityTypes.HOGLIN);
		register(new ZoglinKind(), EntityTypes.ZOGLIN);
		register(new GhastKind(), EntityTypes.GHAST);
		register(new PillagerKind(), EntityTypes.PILLAGER);
		register(new VindicatorKind(), EntityTypes.VINDICATOR);
		register(new VexKind(), EntityTypes.VEX);
		register(new RavagerKind(), EntityTypes.RAVAGER);
		register(new TraderLlamaKind(), EntityTypes.TRADER_LLAMA);
		register(new SkeletonHorseKind(), EntityTypes.SKELETON_HORSE);
		register(new ZombieHorseKind(), EntityTypes.ZOMBIE_HORSE);
		register(new CamelHuskKind(), EntityTypes.CAMEL_HUSK);
		register(new StriderKind(), EntityTypes.STRIDER);
		register(new NautilusKind(), EntityTypes.NAUTILUS);
		register(new ZombieNautilusKind(), EntityTypes.ZOMBIE_NAUTILUS);
	}

	public static void register(PetKind kind, EntityType<?>... types) {
		for (EntityType<?> type : types) {
			if (BY_TYPE.put(type, kind) != null) {
				throw new IllegalStateException("Two pet kinds for " + type);
			}
		}
		KINDS.add(kind);
	}

	/** The skill tree of a pet of this type: its kind's, or the shared fighter tree for combat mobs without one. */
	public static SkillTree tree(EntityType<?> type) {
		PetKind kind = BY_TYPE.get(type);
		return kind == null ? SkillTrees.get(SkillTrees.FIGHTER) : kind.tree();
	}

	public static @Nullable PetKind of(EntityType<?> type) {
		return BY_TYPE.get(type);
	}

	public static @Nullable PetKind of(@Nullable Entity entity) {
		return entity == null ? null : BY_TYPE.get(entity.getType());
	}

	public static List<PetKind> all() {
		return Collections.unmodifiableList(KINDS);
	}
}
