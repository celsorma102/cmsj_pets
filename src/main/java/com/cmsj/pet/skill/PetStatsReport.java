package com.cmsj.pet.skill;

import com.cmsj.pet.PetData;
import com.cmsj.pet.Pets;
import com.cmsj.pet.level.PetProfiles;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Everything the attributes tab of the pet menu shows, worked out on the server: the pet's real attribute values
 * (clients only learn some of them), what its levels and skills added, and the effects its hits carry.
 */
public final class PetStatsReport {
	/** Mobs whose own hits carry an effect, see lang {@code screen.cmsj_pets.stats.contact.<id>}. */
	private static final Set<String> CONTACT = Set.of("cave_spider", "bee", "wither_skeleton", "husk", "stray", "bogged", "blaze");
	/** Skills that put an effect on what the pet hits: listed under effects instead of skills. */
	private static final Set<PetStat> EFFECT_STATS = Set.of(PetStat.BURN, PetStat.SLOW, PetStat.WEAKEN, PetStat.POISON, PetStat.STUN,
			PetStat.MARK);

	private PetStatsReport() {
	}

	public enum Section {
		GENERAL, OFFENSE, DEFENSE, MOVEMENT, EFFECTS, SKILLS;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public record Entry(Section section, Component label, Component value) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.idMapper(i -> Section.values()[Math.floorMod(i, Section.values().length)], Section::ordinal), Entry::section,
				ComponentSerialization.STREAM_CODEC, Entry::label,
				ComponentSerialization.STREAM_CODEC, Entry::value,
				Entry::new);
	}

	private static Component tr(String key, Object... args) {
		return Component.translatable("screen.cmsj_pets.stats." + key, args);
	}

	public static List<Entry> build(Mob pet) {
		PetData data = Pets.get(pet);
		List<Entry> out = new ArrayList<>();
		if (data == null) {
			return out;
		}
		int maxLevel = PetProfiles.get(pet.getType()).maxLevel();
		double share = PetSkills.share(pet);
		out.add(new Entry(Section.GENERAL, tr("level"), Component.literal(data.level() + "/" + maxLevel)));
		out.add(new Entry(Section.GENERAL, tr("strength"), Component.literal(Math.round(share * 100.0) + "%")));
		out.add(new Entry(Section.GENERAL, tr("health"), Component.literal(trim(pet.getHealth()) + "/" + trim(pet.getMaxHealth()))));

		attribute(out, Section.OFFENSE, "attack_damage", pet, Attributes.ATTACK_DAMAGE, 0.0, "");
		attribute(out, Section.OFFENSE, "attack_knockback", pet, Attributes.ATTACK_KNOCKBACK, 0.0, "");
		out.add(new Entry(Section.OFFENSE, tr("ranged"), Component.literal("x" + trim((float) share))));

		attribute(out, Section.DEFENSE, "armor", pet, Attributes.ARMOR, 0.0, "");
		attribute(out, Section.DEFENSE, "armor_toughness", pet, Attributes.ARMOR_TOUGHNESS, 0.0, "");
		double resistance = pet.getAttributes().hasAttribute(Attributes.KNOCKBACK_RESISTANCE) ? pet.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) : 0.0;
		if (resistance > 0.0) {
			out.add(new Entry(Section.DEFENSE, tr("knockback_resistance"), Component.literal(Math.round(resistance * 100.0) + "%")));
		}

		attribute(out, Section.MOVEMENT, "speed", pet, Attributes.MOVEMENT_SPEED, -1.0, "");
		attribute(out, Section.MOVEMENT, "flying_speed", pet, Attributes.FLYING_SPEED, 0.0, "");
		attribute(out, Section.MOVEMENT, "follow_range", pet, Attributes.FOLLOW_RANGE, 0.0, "");

		String id = BuiltInRegistries.ENTITY_TYPE.getKey(pet.getType()).getPath();
		if (CONTACT.contains(id)) {
			out.add(new Entry(Section.EFFECTS, tr("contact"), tr("contact." + id)));
		}
		SkillTree tree = PetSkills.tree(pet);
		for (SkillNode node : tree.nodes()) {
			int rank = data.rank(node.id());
			if (rank <= 0 || node.effects().isEmpty()) {
				continue;
			}
			PetStat main = node.mainStat();
			Section section = EFFECT_STATS.contains(main) ? Section.EFFECTS : Section.SKILLS;
			String effect = main.unit() == PetStat.Unit.FLAG ? "" : " " + main.format(node.value(rank));
			out.add(new Entry(section, Component.translatable(node.key()), Component.literal(rank + "/" + node.maxRank() + effect)));
		}
		return out;
	}

	/** Adds the attribute if the mob has it and its value is above {@code floor} (pass -1 to always show it). */
	private static void attribute(List<Entry> out, Section section, String key, Mob pet, Holder<Attribute> attribute, double floor, String unit) {
		if (!pet.getAttributes().hasAttribute(attribute)) {
			return;
		}
		double value = pet.getAttributeValue(attribute);
		if (value > floor) {
			out.add(new Entry(section, tr(key), Component.literal(trim((float) value) + unit)));
		}
	}

	private static String trim(float value) {
		return value == Math.round(value) ? Integer.toString(Math.round(value)) : String.format(Locale.ROOT, "%.2f", value);
	}
}
