package com.cmsj.pet.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * Everything a skill can raise. Attribute stats become attribute modifiers; the others are read by the
 * ability hooks ({@link PetAbilities}). A pet's value of a stat is the sum of {@code perRank * rank} of its skills.
 */
public enum PetStat {
	MAX_HEALTH(Unit.FLAT, Attributes.MAX_HEALTH, AttributeModifier.Operation.ADD_VALUE),
	ARMOR(Unit.FLAT, Attributes.ARMOR, AttributeModifier.Operation.ADD_VALUE),
	ATTACK_DAMAGE(Unit.FLAT, Attributes.ATTACK_DAMAGE, AttributeModifier.Operation.ADD_VALUE),
	SPEED(Unit.PERCENT, Attributes.MOVEMENT_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
	FOLLOW_RANGE(Unit.BLOCKS, Attributes.FOLLOW_RANGE, AttributeModifier.Operation.ADD_VALUE),
	KNOCKBACK_RESISTANCE(Unit.PERCENT, Attributes.KNOCKBACK_RESISTANCE, AttributeModifier.Operation.ADD_VALUE),

	/** Health healed every 5 seconds. */
	REGEN(Unit.FLAT),
	CRIT_CHANCE(Unit.PERCENT),
	DODGE(Unit.PERCENT),
	LIFESTEAL(Unit.PERCENT),
	/** Extra damage while the pet is below half health. */
	FURY(Unit.PERCENT),
	/** Extra damage against targets below 30% health. */
	EXECUTE(Unit.PERCENT),
	THORNS(Unit.PERCENT),
	PROJECTILE_GUARD(Unit.PERCENT),
	FIRE_GUARD(Unit.PERCENT),
	BLAST_GUARD(Unit.PERCENT),
	/** On hit: seconds of fire / Slowness / Weakness / Poison / heavy Slowness. */
	BURN(Unit.SECONDS),
	SLOW(Unit.SECONDS),
	WEAKEN(Unit.SECONDS),
	POISON(Unit.SECONDS),
	STUN(Unit.SECONDS),
	/** On hit: marks the target; the owner and the owner's pets deal this much more damage to it. */
	MARK(Unit.PERCENT),
	SHOCKWAVE(Unit.FLAT),

	ARROW_DAMAGE(Unit.FLAT),
	DRAW_SPEED(Unit.PERCENT),
	VOLLEY(Unit.FLAG),
	SCAVENGER(Unit.PERCENT),
	HUNTER_SENSE(Unit.FLAG),

	EXPLOSION_DAMAGE(Unit.PERCENT),
	BLAST_RADIUS(Unit.BLOCKS),
	FUSE(Unit.PERCENT),
	RECHARGE(Unit.PERCENT),
	HEALING_BLAST(Unit.FLAT),
	CHARGED(Unit.FLAG),
	LAST_SPARK(Unit.FLAG),

	WAR_CRY(Unit.FLAG),
	UNDYING(Unit.FLAG),

	// ---- catalogue: generic
	JUMP(Unit.FLAT, Attributes.JUMP_STRENGTH, AttributeModifier.Operation.ADD_VALUE),
	/** Less damage from every source. */
	DAMAGE_GUARD(Unit.PERCENT),
	/** Extra damage from magic (potions, notes). */
	MAGIC_DAMAGE(Unit.PERCENT),

	// ---- wolf
	/** Extra damage for each of the owner's other pets within 8 blocks (up to 3). */
	PACK(Unit.PERCENT),
	/** Alpha howl: Strength and Speed for the owner's pets while fighting. */
	HOWL(Unit.FLAG),
	/** Guardian: leaps at whoever hurts the owner. */
	GUARDIAN(Unit.FLAG),
	/** Loyalty: less damage while the owner is close. */
	LOYALTY(Unit.FLAG),

	// ---- zombie
	/** Horde: a kill raises a zombie ally for a while. */
	HORDE(Unit.FLAG),
	/** Feast: kills feed the owner. */
	FEAST(Unit.FLAG),
	/** Immune to Poison, Weakness, Slowness and Hunger. */
	RESILIENT(Unit.FLAG),

	// ---- spider
	/** Ambush: double damage on the first hit on each target. */
	AMBUSH(Unit.FLAG),
	/** Web: hits trap the target in a cobweb. */
	WEB(Unit.FLAG),
	/** Cocoon: at low health, wraps itself and heals. */
	COCOON(Unit.FLAG),

	// ---- blaze
	/** Inferno: fireballs burst and burn enemies around the hit. */
	INFERNO(Unit.FLAG),
	/** Fire blessing: Fire Resistance for the owner nearby. */
	FIRE_BLESSING(Unit.FLAG),
	/** Flame shield: melee attackers burn and get hurt. */
	FLAME_SHIELD(Unit.FLAG),

	// ---- breeze
	/** Cyclone: wind charges lift the target and hurt more. */
	CYCLONE(Unit.FLAG),
	/** Updraft: no fall damage for the owner nearby. */
	UPDRAFT(Unit.FLAG),
	/** Gust guard: melee attackers are blown away. */
	GUST_GUARD(Unit.FLAG),

	// ---- witch
	/** Corrosion: harmful potions also wither. */
	CORROSION(Unit.FLAG),
	/** Healer: heals the owner and the owner's pets when they are hurt. */
	HEALER(Unit.FLAG),
	/** Elixir: drinks a strong potion at low health. */
	ELIXIR(Unit.FLAG),

	// ---- bee
	/** Faster stinger regrowth. */
	STINGER(Unit.PERCENT),
	/** Swarm: a sting calls two helper bees. */
	SWARM(Unit.FLAG),
	/** Pollinator: crops around the owner grow. */
	POLLINATOR(Unit.FLAG),
	/** Honey aura: Absorption for the owner. */
	HONEY_AURA(Unit.FLAG),

	// ---- fox
	/** Picks up items in this radius and brings them to the owner. */
	COLLECT_RADIUS(Unit.BLOCKS),
	/** Plunder: enemies killed by the fox drop their loot twice. */
	PLUNDER(Unit.FLAG),
	/** Lucky find: digs up a small treasure now and then. */
	LUCKY_FIND(Unit.FLAG),
	/** Trickster: invisibility and speed after being hurt. */
	TRICKSTER(Unit.FLAG),

	// ---- allay
	/** Damage of the allay's sharp note. */
	NOTE_DAMAGE(Unit.FLAT),
	/** Symphony: the note jumps to two more enemies. */
	SYMPHONY(Unit.FLAG),
	/** Magnet: items around the owner fly into their inventory. */
	MAGNET(Unit.FLAG),
	/** Lullaby: calms and slows enemies around. */
	LULLABY(Unit.FLAG),

	// ---- horse
	/** Damage of the kick at melee attackers. */
	KICK(Unit.FLAT),
	/** Trample: running into enemies while ridden hurts them. */
	TRAMPLE(Unit.FLAG),
	/** Gallop: a burst of speed every 20 s while ridden. */
	GALLOP(Unit.FLAG),
	/** Rider guard: the rider takes less damage. */
	RIDER_GUARD(Unit.FLAG),

	// ---- second combat batch, see kind.combat
	// polar bear
	/** Maul: a heavy blow that hits every enemy around the target. */
	MAUL(Unit.FLAG),
	/** Frost walk: water freezes under the bear and its owner. */
	FROST_WALK(Unit.FLAG),
	/** Protective instinct: Strength and Resistance when the owner is hurt. */
	PROTECTIVE_INSTINCT(Unit.FLAG),
	// enderman
	/** Shadow step: teleports behind a far target; the next hit deals double. */
	SHADOW_STEP(Unit.FLAG),
	/** Void pocket: opens the owner's ender chest. */
	VOID_POCKET(Unit.FLAG),
	/** Rain ward: no longer hurt by water and rain. */
	RAIN_WARD(Unit.FLAG),
	// slime
	/** Crush: landing on enemies hurts and slows them. */
	CRUSH(Unit.FLAG),
	/** Split: in a fight, buds off two small slimes for a while. */
	SPLIT(Unit.FLAG),
	/** Sticky body: melee attackers get stuck. */
	STICKY_BODY(Unit.FLAG),
	// evoker
	/** Fang storm: a ring of fangs rises around whoever the fangs bite. */
	FANG_STORM(Unit.FLAG),
	/** Legion: two more vexes in every summon. */
	LEGION(Unit.FLAG),
	/** Undying pact: saves the owner from death like a totem. */
	UNDYING_PACT(Unit.FLAG),

	// ---- third combat batch, see kind.combat
	// iron golem
	/** Seismic slam: a hit shakes the ground, hurting and launching the enemies around the target. */
	SEISMIC_SLAM(Unit.FLAG),
	/** Taunt: monsters going for the owner turn to the golem. */
	TAUNT(Unit.FLAG),
	/** Iron skin: Resistance II and Absorption when its health runs low. */
	IRON_SKIN(Unit.FLAG),
	// snow golem
	/** Blizzard: a fan of snowballs every few seconds. */
	BLIZZARD(Unit.FLAG),
	/** Deep freeze: snowballs freeze and slow. */
	DEEP_FREEZE(Unit.FLAG),
	/** Cold heart: no longer melts in heat, rain or water. */
	COLD_HEART(Unit.FLAG),
	// cave spider
	/** Neurotoxin: bites always poison (Poison II, any difficulty) and cause Nausea. */
	NEUROTOXIN(Unit.FLAG),
	/** Brood: in a fight, calls two cave spiders for a while. */
	BROOD(Unit.FLAG),
	/** Antivenom: the spider and its owner can't be poisoned. */
	ANTIVENOM(Unit.FLAG),
	// wither skeleton
	/** Decay: every hit makes the Wither on the target stronger (up to III). */
	DECAY(Unit.FLAG),
	/** Skull collector: its kills may drop the victim's head. */
	SKULL_COLLECTOR(Unit.FLAG),
	/** Soul shield: the owner can't get Wither and resists fire while burning. */
	SOUL_SHIELD(Unit.FLAG),

	// ---- husk, see kind.combat.HuskKind
	/** Famished sands: hits give Hunger II; hungry targets take more damage. */
	FAMISHED_SANDS(Unit.FLAG),
	/** Dust storm: while fighting, blinds the enemies around it now and then. */
	DUST_STORM(Unit.FLAG),
	/** Mummified: its hunger drains at half speed and fire hurts it less. */
	MUMMIFIED(Unit.FLAG),

	// ---- drowned, see kind.combat.DrownedKind
	/** Storm trident: thrown tridents hit harder and call lightning in a thunderstorm. */
	STORM_TRIDENT(Unit.FLAG),
	/** Undertow: pulls enemies in the water to it and slows them. */
	UNDERTOW(Unit.FLAG),
	/** Drowned breath: heals and swims faster in water. */
	DROWNED_BREATH(Unit.FLAG),

	// ---- zombie villager, see kind.combat.ZombieVillagerKind
	/** Villager fury: hits harder with its owner close by. */
	VILLAGER_FURY(Unit.FLAG),
	/** Trade: a bonus from its profession. */
	TRADE(Unit.FLAG),
	/** Almost cured: a golden apple heals it fully and gives Absorption. */
	ALMOST_CURED(Unit.FLAG),

	// ---- stray, see kind.combat.StrayKind
	/** Piercing ice: slowed targets take more arrow damage. */
	PIERCING_ICE(Unit.FLAG),
	/** Frost arrow: every third arrow that hits freezes the target in place. */
	FROST_ARROW(Unit.FLAG),
	/** Eternal cold: immune to Slowness and freezing. */
	ETERNAL_COLD(Unit.FLAG),

	// ---- bogged, see kind.combat.BoggedKind
	/** Spores: the Poison of its arrows is stronger and lasts twice as long. */
	SPORES(Unit.FLAG),
	/** Harvest: sheared mushrooms grow back. */
	HARVEST(Unit.FLAG),
	/** Swamp: immune to Poison, heals in water or mud. */
	SWAMP(Unit.FLAG),

	// ---- parched, see kind.combat.ParchedKind
	/** Thirst: weakened targets it hits lose armor for a while. */
	THIRST(Unit.FLAG),
	/** Mirage: turns invisible for a moment when hit. */
	MIRAGE(Unit.FLAG),
	/** Desert rider: riding a mount of its owner, both take less damage. */
	DESERT_RIDER(Unit.FLAG),

	// ---- magma cube, see kind.combat.MagmaCubeKind
	/** Molten landing: each landing near enemies burns them. */
	MOLTEN_LANDING(Unit.FLAG),
	/** Embers: enemies that touch it or hit it up close catch fire. */
	EMBERS(Unit.FLAG),
	/** Lava core: heals while in lava. */
	LAVA_CORE(Unit.FLAG),

	// ---- batch 2 mounts, see kind.mount
	/** Merchant caravan (trader llama): the owner's other llamas nearby walk faster. */
	MERCHANT_CARAVAN(Unit.FLAG),
	/** Merchant bag (trader llama): one more row of saddlebags and now and then an emerald. */
	MERCHANT_BAG(Unit.FLAG),
	/** Escort (trader llama): spits weakening spit at attackers and calls the owner's fighters. */
	ESCORT(Unit.FLAG),
	/** Sunken gallop (skeleton horse): full speed underwater, and the rider breathes. */
	SUNKEN_GALLOP(Unit.FLAG),
	/** Skeleton cavalry (skeleton horse): a skeleton pet of the owner rides it when the owner doesn't. */
	SKELETON_CAVALRY(Unit.FLAG),
	/** Hard bones (skeleton horse): immune to Poison and Wither. */
	HARD_BONES(Unit.FLAG),
	/** Tireless stride (zombie horse): soul sand and powder snow don't slow it. */
	TIRELESS_STRIDE(Unit.FLAG),
	/** Rotten pack (zombie horse): picks up rotten flesh and bones on the way. */
	ROTTEN_PACK(Unit.FLAG),
	/** Carrion feast (zombie horse): rotten flesh heals it and gives Absorption. */
	CARRION_FEAST(Unit.FLAG),
	/** Dune dash (camel husk): dashes go farther on sand. */
	DUNE_DASH(Unit.FLAG),
	/** Armed pillion (camel husk): a fighting pet of the owner rides in the back seat. */
	ARMED_PILLION(Unit.FLAG),
	/** Dry hide (camel husk): cacti and fire don't hurt it. */
	DRY_HIDE(Unit.FLAG),
	/** Lava walker (strider): faster on lava and steered without a fungus on a stick. */
	LAVA_WALKER(Unit.FLAG),
	/** Heat shield (strider): its rider doesn't burn. */
	HEAT_SHIELD(Unit.FLAG),
	/** Thermal skin (strider): never cold or slow out of lava. */
	THERMAL_SKIN(Unit.FLAG),
	/** Deep dash (nautilus): dashes recharge faster and go farther. */
	DEEP_DASH(Unit.FLAG),
	/** Bubbles (nautilus): the owner's pets around share the Breath of the Nautilus. */
	BUBBLES(Unit.FLAG),
	/** Shell (nautilus): takes less damage, none from tridents of drowned. */
	SHELL(Unit.FLAG),
	/** Dead current (zombie nautilus): faster in water at night. */
	DEAD_CURRENT(Unit.FLAG),
	/** Drowned rider (zombie nautilus): a drowned pet of the owner rides it when the owner doesn't. */
	DROWNED_RIDER(Unit.FLAG),
	/** Undead body (zombie nautilus): immune to Poison, heals on kills. */
	UNDEAD_BODY(Unit.FLAG),

	// ---- batch 3 Nether, see kind.combat
	/** Golden edge (piglin): golden weapons hit harder and never wear out. */
	GOLDEN_EDGE(Unit.FLAG),
	/** Barter (piglin): trades a gold ingot from the owner for vanilla barter loot. */
	BARTER(Unit.FLAG),
	/** Golden gleam (piglin): each golden armor piece takes off some damage. */
	GOLDEN_GLEAM(Unit.FLAG),
	/** Axe blow (piglin brute): breaks shields and hits armored targets harder. */
	AXE_BLOW(Unit.FLAG),
	/** Bastion guard (piglin brute): now and then draws the enemies around on itself. */
	BASTION_GUARD(Unit.FLAG),
	/** Unshaken (piglin brute): below half health, Resistance and no knockback. */
	UNSHAKEN(Unit.FLAG),
	/** Nether horde (zombified piglin): stronger for each zombified piglin of the owner around. */
	NETHER_HORDE(Unit.FLAG),
	/** Collective rage (zombified piglin): its attacker gets the owner's whole pack on them. */
	COLLECTIVE_RAGE(Unit.FLAG),
	/** Golden meat (zombified piglin): gold nuggets and ingots from the owner heal it. */
	GOLDEN_MEAT(Unit.FLAG),
	/** Gore toss (hoglin): its toss throws higher. */
	GORE_TOSS(Unit.FLAG),
	/** Meat feast (hoglin): its kills may drop a cooked porkchop. */
	MEAT_FEAST(Unit.FLAG),
	/** Thick leather (hoglin): less melee damage, no knockback. */
	THICK_LEATHER(Unit.FLAG),
	/** Blind fury (zoglin): stronger for each enemy around. */
	BLIND_FURY(Unit.FLAG),
	/** Terror (zoglin): fighting, it slows the enemies around. */
	TERROR(Unit.FLAG),
	/** Ravenous undead (zoglin): heals on kills. */
	RAVENOUS_UNDEAD(Unit.FLAG),
	/** Greater fireball (ghast): its explosions are bigger. */
	GREATER_FIREBALL(Unit.FLAG),
	/** Sky watch (ghast): enemies around glow. */
	SKY_WATCH(Unit.FLAG),
	/** Rebound (ghast): fireballs sent at it fly back to whoever sent them. */
	REBOUND(Unit.FLAG),

	// ---- batch 4 illagers, see kind.combat and kind.mount
	/** War fireworks (pillager): every 4th bolt that hits bursts into a firework blast. */
	WAR_FIREWORKS(Unit.FLAG),
	/** War banner (pillager): with a banner on its head, the owner's pets around hit harder. */
	WAR_BANNER(Unit.FLAG),
	/** Formation (pillager): armor for each other illager of the owner around. */
	FORMATION(Unit.FLAG),
	/** Fierce axe (vindicator): critical hits that also knock shields down. */
	FIERCE_AXE(Unit.FLAG),
	/** Breacher (vindicator): goes through wooden and iron doors. */
	BREACHER(Unit.FLAG),
	/** Onslaught (vindicator): charging a target, Resistance. */
	ONSLAUGHT(Unit.FLAG),
	/** Phantom blade (vex): its hits ignore part of the armor. */
	PHANTOM_BLADE(Unit.FLAG),
	/** Phase (vex): flies through walls. */
	PHASE(Unit.FLAG),
	/** Ethereal (vex): may dodge any damage. */
	ETHEREAL(Unit.FLAG),
	/** War roar (ravager): now and then roars, hurting and pushing back the enemies around. */
	WAR_ROAR(Unit.FLAG),
	/** War mount (ravager): ridden, it gores what its owner attacks. */
	WAR_MOUNT(Unit.FLAG),
	/** War plating (ravager): less melee damage, no knockback. */
	WAR_PLATING(Unit.FLAG),
	/** Spectral blades (evoker): more damage for the vexes it summons. */
	VEX_POWER(Unit.PERCENT),

	// ---- sustenance (passive) pets, see kind.sustenance
	/** Chance of one more item per production (over 100%: more items). */
	YIELD(Unit.PERCENT),
	/** Shorter time between productions. */
	PRODUCE_RATE(Unit.PERCENT),
	/** Chance of the rare item in a production. */
	QUALITY(Unit.PERCENT),
	/** Productions go straight to the owner's inventory. */
	BARN(Unit.FLAG),
	/** More blocks of range for the pet's auras. */
	AURA_RANGE(Unit.BLOCKS),
	/** Longer buffs and effects. */
	BUFF_DURATION(Unit.PERCENT),
	/** More experience for the owner's pets nearby. */
	INSPIRE(Unit.PERCENT),
	/** Seconds of Speed II when hurt. */
	FLEE(Unit.SECONDS),
	/** Whoever hurts the pet glows. */
	ALARM(Unit.FLAG),
	// cow
	ENCHANTED_MILK(Unit.FLAG),
	SANCTUARY(Unit.FLAG),
	HERD_BOND(Unit.FLAG),
	// chicken
	GOLDEN_EGG(Unit.FLAG),
	SKY_RIDE(Unit.FLAG),
	PHOENIX(Unit.FLAG),
	// sheep
	ENDLESS_WOOL(Unit.FLAG),
	WOOL_MANTLE(Unit.FLAG),
	WOOL_CLOUD(Unit.FLAG),
	// pig
	TRUFFLE(Unit.FLAG),
	FULL_BELLY(Unit.FLAG),
	STEED(Unit.FLAG),
	// rabbit
	BURROW(Unit.FLAG),
	LUCKY_FOOT(Unit.FLAG),
	BLINK(Unit.FLAG),
	// goat
	SHEPHERD(Unit.FLAG),
	WAR_HORN(Unit.FLAG),
	/** Mountain feet: no fall damage and no knockback. */
	MOUNTAIN_FEET(Unit.FLAG, Attributes.KNOCKBACK_RESISTANCE, AttributeModifier.Operation.ADD_VALUE),

	// ---- second sustenance batch, see kind.sustenance
	// sniffer
	ANCIENT_DIG(Unit.FLAG),
	DIG_BUDDY(Unit.FLAG),
	/** Ancient bulk: less damage and no knockback. */
	ANCIENT_BULK(Unit.FLAG, Attributes.KNOCKBACK_RESISTANCE, AttributeModifier.Operation.ADD_VALUE),
	// cat
	HUNTER_GIFT(Unit.FLAG),
	CREEPER_WARD(Unit.FLAG),
	NINE_LIVES(Unit.FLAG),
	// axolotl
	PEARL_DIVER(Unit.FLAG),
	TIDAL_BLESSING(Unit.FLAG),
	HYDRATED(Unit.FLAG),
	// armadillo
	ARMOR_SMITH(Unit.FLAG),
	SHELL_GUARD(Unit.FLAG),
	SPIKED_SHELL(Unit.FLAG),
	// mooshroom
	SUSPICIOUS_STEW(Unit.FLAG),
	MUSHROOM_FEAST(Unit.FLAG),
	SPORE_CLOUD(Unit.FLAG),
	// parrot
	PIRATE_LOOT(Unit.FLAG),
	LOOKOUT(Unit.FLAG),
	EVASIVE_FLIGHT(Unit.FLAG),

	// ---- third sustenance batch, see kind.sustenance
	// ocelot
	JUNGLE_FORAGER(Unit.FLAG),
	SILENT_STRIDE(Unit.FLAG),
	FELINE_DODGE(Unit.FLAG),
	// panda
	BAMBOO_FEAST(Unit.FLAG),
	CALMING_PRESENCE(Unit.FLAG),
	PLUSH_FUR(Unit.FLAG),
	// frog
	SWAMP_FORAGER(Unit.FLAG),
	FROG_LEAP(Unit.FLAG),
	AMPHIBIOUS(Unit.FLAG),
	// turtle
	EGG_LAYER(Unit.FLAG),
	BREATH_GUARD(Unit.FLAG),
	HARDSHELL(Unit.FLAG),
	// bat
	CAVE_FORAGER(Unit.FLAG),
	NIGHT_SIGHT(Unit.FLAG),
	NOCTURNAL(Unit.FLAG),

	// ---- mounts, see PetMounts
	FLY_SPEED(Unit.PERCENT, Attributes.FLYING_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
	WATER_SPEED(Unit.PERCENT, Attributes.WATER_MOVEMENT_EFFICIENCY, AttributeModifier.Operation.ADD_VALUE),
	/** Less fall damage for the mount and its rider. */
	FALL_GUARD(Unit.PERCENT),
	/** Seconds of Speed II when the mount or its rider is hurt. */
	SPUR(Unit.SECONDS),
	/** Slower hunger. */
	TIRELESS(Unit.PERCENT),
	/** Rows of 9 slots of the saddlebags. */
	SADDLEBAGS(Unit.FLAT),
	/** Blocks around the ridden mount from which items fly into the saddlebags (or to the rider). */
	COLLECT(Unit.BLOCKS),
	/** Less damage for the owner while riding. */
	RIDER_SHIELD(Unit.PERCENT),
	/** Night Vision for the owner while riding. */
	NIGHT_EYES(Unit.FLAG),
	// donkey and mule
	CARAVAN(Unit.FLAG),
	DEEP_BAGS(Unit.FLAG),
	STUBBORN_KICK(Unit.FLAG),
	// llama
	TREK(Unit.FLAG),
	SPIT_GUARD(Unit.FLAG),
	THICK_WOOL(Unit.FLAG),
	// camel
	DUNE_RUNNER(Unit.FLAG),
	OASIS(Unit.FLAG),
	SANDSTORM(Unit.FLAG),
	// happy ghast
	TAILWIND(Unit.FLAG),
	CLOUD_DOCK(Unit.FLAG),
	GHAST_GUARD(Unit.FLAG),
	/** Extra knockback of the arrows a pet shoots from a bow, like Punch levels. */
	BOW_KNOCKBACK(Unit.FLAT),
	/** Extra enemies the arrows a pet shoots from a crossbow go through, like Piercing levels. */
	PIERCE(Unit.FLAT),
	/** Share of the damage a pet blocks with a shield that goes back to whoever dealt it. */
	SHIELD_COUNTER(Unit.PERCENT);

	/** The stat by its lowercase name, as data packs write it. */
	public static final Codec<PetStat> CODEC = Codec.STRING.comapFlatMap(PetStat::byName, stat -> stat.name().toLowerCase(Locale.ROOT));

	private final Unit unit;
	private final @Nullable Holder<Attribute> attribute;
	private final AttributeModifier.Operation operation;

	PetStat(Unit unit) {
		this(unit, null, AttributeModifier.Operation.ADD_VALUE);
	}

	PetStat(Unit unit, @Nullable Holder<Attribute> attribute, AttributeModifier.Operation operation) {
		this.unit = unit;
		this.attribute = attribute;
		this.operation = operation;
	}

	public Unit unit() {
		return unit;
	}

	public @Nullable Holder<Attribute> attribute() {
		return attribute;
	}

	public AttributeModifier.Operation operation() {
		return operation;
	}

	/** How a value of this stat is shown: "+1.5", "12%", "3 s", "4 blocks". */
	public String format(float value) {
		return switch (unit) {
			case FLAT -> trim(value);
			case PERCENT -> trim(value * 100.0F) + "%";
			case SECONDS -> trim(value) + "s";
			case BLOCKS -> trim(value);
			case FLAG -> "";
		};
	}

	private static String trim(float value) {
		float rounded = Math.round(value * 100.0F) / 100.0F;
		return rounded == (int) rounded ? Integer.toString((int) rounded) : String.format(Locale.ROOT, "%s", rounded);
	}

	public enum Unit {
		FLAT, PERCENT, SECONDS, BLOCKS, FLAG
	}

	private static DataResult<PetStat> byName(String name) {
		try {
			return DataResult.success(valueOf(name.toUpperCase(Locale.ROOT)));
		} catch (IllegalArgumentException e) {
			return DataResult.error(() -> "Unknown pet stat: " + name);
		}
	}
}
