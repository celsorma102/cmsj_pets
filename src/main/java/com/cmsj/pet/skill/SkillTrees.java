package com.cmsj.pet.skill;

import com.cmsj.Cmsj_pets;
import com.cmsj.pet.PetCategory;
import com.cmsj.pet.skill.SkillNode.Effect;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Loads the skill trees from data packs: {@code data/<namespace>/skill_trees/<id>.json}. Every tree has more ranks
 * than a level 30 pet has points (30), so every pet is built differently.
 * <p>
 * A tree lists its {@code nodes}, or names a {@code template} (a file under {@code skill_trees/templates/}) whose
 * {@code slot} nodes it fills with its {@code slots}: the common nodes of every sustenance pet or mount around the
 * few that are its own. The server sends the resolved trees to its players.
 */
public final class SkillTrees extends SimpleJsonResourceReloadListener<SkillTrees.TreeFile> {
	/** The tree of every combat pet without one of its own. */
	public static final String FIGHTER = "fighter";
	private static final String KEY = "skill.cmsj_pets.";
	private static final String TEMPLATES = "templates/";
	private static final SkillTree EMPTY = new SkillTree(FIGHTER, List.of(), PetCategory.COMBAT);

	private static Map<String, SkillTree> trees = Map.of();

	private SkillTrees() {
		super(TreeFile.CODEC, FileToIdConverter.json("skill_trees"));
	}

	public static void init() {
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(Cmsj_pets.id("skill_trees"), new SkillTrees());
		PayloadTypeRegistry.clientboundPlay().register(SkillTreesPayload.TYPE, SkillTreesPayload.CODEC);
		ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register((player, joined) ->
				ServerPlayNetworking.send(player, new SkillTreesPayload(List.copyOf(trees.values()))));
	}

	/** The tree with this id, or the fighter's when there is none. */
	public static SkillTree get(String id) {
		SkillTree tree = trees.get(id);
		if (tree != null) {
			return tree;
		}
		return trees.getOrDefault(FIGHTER, EMPTY);
	}

	public static Collection<SkillTree> all() {
		return trees.values();
	}

	/** On the client of a remote server: the trees the server sent. */
	public static void set(List<SkillTree> received) {
		Map<String, SkillTree> map = new LinkedHashMap<>();
		received.forEach(tree -> map.put(tree.id(), tree));
		trees = Map.copyOf(map);
	}

	@Override
	protected void apply(Map<Identifier, TreeFile> loaded, ResourceManager manager, ProfilerFiller profiler) {
		Map<Identifier, TreeFile> templates = new LinkedHashMap<>();
		loaded.forEach((id, file) -> {
			if (id.getPath().startsWith(TEMPLATES)) {
				templates.put(id.withPath(id.getPath().substring(TEMPLATES.length())), file);
			}
		});
		Map<String, SkillTree> resolved = new LinkedHashMap<>();
		loaded.forEach((id, file) -> {
			if (id.getPath().startsWith(TEMPLATES)) {
				return;
			}
			String treeId = id.getNamespace().equals(Cmsj_pets.MOD_ID) ? id.getPath() : id.toString();
			try {
				resolved.put(treeId, resolve(treeId, file, templates));
			} catch (IllegalArgumentException e) {
				Cmsj_pets.LOGGER.error("Skipping skill tree {}: {}", id, e.getMessage());
			}
		});
		trees = Map.copyOf(resolved);
		Cmsj_pets.LOGGER.info("Loaded {} skill trees", resolved.size());
	}

	private static SkillTree resolve(String treeId, TreeFile file, Map<Identifier, TreeFile> templates) {
		List<SkillNode> nodes = new ArrayList<>();
		if (file.template().isPresent()) {
			TreeFile template = templates.get(file.template().get());
			if (template == null) {
				throw new IllegalArgumentException("no template " + file.template().get());
			}
			for (NodeFile node : template.nodes()) {
				if (node.slot().isEmpty()) {
					nodes.add(node.build(null));
					continue;
				}
				NodeFile fill = file.slots().get(node.slot().get());
				if (fill == null) {
					throw new IllegalArgumentException("slot " + node.slot().get() + " is not filled");
				}
				nodes.add(node.build(fill));
			}
		}
		for (NodeFile node : file.nodes()) {
			nodes.add(node.build(null));
		}
		return new SkillTree(treeId, List.copyOf(nodes), file.category());
	}

	/** A skill tree file, or a template: the common nodes of a kind of tree. */
	public record TreeFile(PetCategory category, Optional<Identifier> template, Map<String, NodeFile> slots, List<NodeFile> nodes) {
		public static final Codec<TreeFile> CODEC = RecordCodecBuilder.create(i -> i.group(
				PetCategory.CODEC.optionalFieldOf("category", PetCategory.COMBAT).forGetter(TreeFile::category),
				Identifier.CODEC.optionalFieldOf("template").forGetter(TreeFile::template),
				Codec.unboundedMap(Codec.STRING, NodeFile.CODEC).optionalFieldOf("slots", Map.of()).forGetter(TreeFile::slots),
				NodeFile.CODEC.listOf().optionalFieldOf("nodes", List.of()).forGetter(TreeFile::nodes)
		).apply(i, TreeFile::new));
	}

	/**
	 * A node as written in a file. In a template a node with a {@code slot} is completed by the tree: the tree gives
	 * its id, icon, stat and maybe its value per rank; the template its place (branch, tier) and ranks.
	 */
	public record NodeFile(Optional<String> slot, Optional<String> id, Optional<SkillBranch> branch, Optional<Integer> tier,
						   Optional<Integer> maxRank, Optional<Item> icon, Optional<PetStat> stat, Optional<Float> perRank) {
		public static final Codec<NodeFile> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.optionalFieldOf("slot").forGetter(NodeFile::slot),
				Codec.STRING.optionalFieldOf("id").forGetter(NodeFile::id),
				SkillBranch.CODEC.optionalFieldOf("branch").forGetter(NodeFile::branch),
				Codec.intRange(0, SkillBranch.tierCount() - 1).optionalFieldOf("tier").forGetter(NodeFile::tier),
				Codec.intRange(1, 10).optionalFieldOf("max_rank").forGetter(NodeFile::maxRank),
				BuiltInRegistries.ITEM.byNameCodec().optionalFieldOf("icon").forGetter(NodeFile::icon),
				PetStat.CODEC.optionalFieldOf("stat").forGetter(NodeFile::stat),
				Codec.FLOAT.optionalFieldOf("per_rank").forGetter(NodeFile::perRank)
		).apply(i, NodeFile::new));

		/** The node, completed by {@code fill} when this is a template slot. */
		SkillNode build(NodeFile fill) {
			String nodeId = pick(fill == null ? id : fill.id, "id");
			Item item = pick(fill == null ? icon : fill.icon, "icon");
			PetStat main = pick(fill == null ? stat : fill.stat, "stat");
			float value = (fill == null ? perRank : fill.perRank.or(() -> perRank)).orElse(1.0F);
			return new SkillNode(nodeId, KEY + nodeId, pick(branch, "branch"), pick(tier, "tier"), pick(maxRank, "max_rank"),
					item, List.of(new Effect(main, value)));
		}

		private <T> T pick(Optional<T> value, String field) {
			return value.orElseThrow(() -> new IllegalArgumentException("a node has no " + field + (slot.map(s -> " (slot " + s + ")").orElse(""))));
		}
	}
}
