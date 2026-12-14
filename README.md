# CMSJ Pets

A Fabric mod for Minecraft **26.4** that lets you capture mobs with a **Collar**, level them up and grow them through skill trees. Combat pets fight at your side, sustenance pets produce items and support you, and mounts carry you and your things.

| | |
|---|---|
| Version | 1.0.0 |
| Minecraft | 26.4 |
| Java | 25 or newer |
| Requires | Fabric Loader 0.20.1+ and Fabric API |
| License | MIT |

## Playing

### Collars

Capture a mob by **right-clicking it with a Collar**. Collars come in four tiers; each recipe uses the previous collar, and a collar captures every mob of its tier and the tiers below.

| Collar | Recipe |
|---|---|
| Leather | 4 leather + 1 string |
| Iron | leather collar surrounded by 4 iron ingots |
| Diamond | iron collar surrounded by 4 diamonds |
| Netherite | diamond collar + 1 netherite ingot (shapeless) |

How a mob accepts the collar depends on its kind (the in-game Bestiary shows it per mob):

- **Hostile mobs**: weaken them first (to 50% health or less by default).
- **Passive mobs**: only babies, or ones you tamed. Frogs and bats have no baby form, so any adult works.
- **Mounts**: tame them the vanilla way first.
- Village iron golems stay with the village; only golems you built accept a collar. A mob that is dying cannot be captured.

### Pet categories

- **Combat**: fight with their own vanilla attacks, follow your orders and stance, and have skill trees of their own.
- **Sustenance** (passive): never attack. They produce items while fed, support you with auras and run from mobs that hunt them.
- **Mounts**: carry you, have saddlebags, and gain XP from the trips you make.

Each category has its own limit of pets out in the world and owned in total (configurable). Only one mount is out at a time.

### The pet menu

Press **P** to open your pets (rebindable under *CMSJ Pets*). The menu of a pet has tabs:

- **Status**: health, hunger, orders and stance.
- **Skills**: one point per level, plus a bonus point at levels 10, 20 and 30. Skills can be reset.
- **Attributes**: the pet's real numbers: health, damage, armor, speed, hit effects and learned skills.
- **Saddlebags** (mounts only).

### Levels and strength

Pets level up to 30 (set per mob) with XP from damage, kills, production and mounted travel. A level 1 pet has 50% of the vanilla mob's health and damage. Each level adds more, and **mobs that need a better collar grow faster**:

| Collar | Per level | Level 30, before skills |
|---|---|---|
| Leather | 2% | 108% of the mob |
| Iron | 3% | 137% |
| Diamond | 4.5% | 180% |
| Netherite | 6% | 224% |

Skills come on top of this.

### Bestiary

Defeat a mob (yourself or with a pet) to unlock its page: collar tier, max level, how to capture it and its unique skills.

### Commands

For operators:

- `/pets level <player> <level>`: sets the level of the player's pets.
- `/pets xp <player> <amount>`: gives XP to the player's pets.

## Pets available

**Combat**: zombie, skeleton, creeper, wolf, spider, cave spider, blaze, breeze, witch, bee, fox, allay, polar bear, enderman, slime, magma cube, iron golem, snow golem, wither skeleton, husk, drowned, zombie villager, stray, bogged, parched, piglin, piglin brute, zombified piglin, hoglin, zoglin, ghast, pillager, vindicator, evoker, vex and ravager.

**Mounts**: horse, donkey, mule, llama, trader llama, camel, camel husk, happy ghast, strider, nautilus, zombie nautilus, skeleton horse and zombie horse.

**Sustenance**: cow, chicken, sheep, pig, rabbit, goat, sniffer, cat, axolotl, armadillo, mooshroom, parrot, ocelot, panda, frog, turtle and bat.

Planned next: dolphin, squid and glow squid, then phantom, guardian, shulker, endermite, silverfish, creaking, copper golem, sulfur cube and warden.

## Guns (optional, TACZ Refabricated)

With TACZ Refabricated for 26.4 installed, a combat pet holding a gun in its main hand shoots with it.

- Put the ammunition in the pet's off hand; it reloads from there. Pets of the skeleton family (skeleton, stray, bogged, wither skeleton, parched) spend none.
- Levels matter a lot, most near the top: longer bursts and shorter pauses.
- Each type of gun is used its own way:

| Gun type | Bullets per burst (level 1 to 30) | Pause | Range | |
|---|---|---|---|---|
| Pistol | 1 to 3 | short | 20 | |
| SMG | 2 to 7 | short | 18 | |
| Rifle (and types from gun packs) | 1 to 5 | medium | 28 | |
| DMR | 1 to 2 | medium | 36 | aims before firing |
| Sniper | 1 | long | 48 | aims before firing |
| Shotgun | 1 to 2 | long | 8 | closes in |
| Machine gun | 3 to 12 | long | 28 | |
| Rocket or grenade launcher | 1 | very long | 32 | skeletons spend ammunition too; no shot with a friend near the target |

| Skeleton family | Level 1 | Level 30 |
|---|---|---|
| Bullet damage | -30% | +60% |
| Spread | 40% wider | 70% narrower |
| Reload | 30% slower | 60% faster |
| Range | 20% shorter | 60% longer (64 at most) |

The attack skills of the pet's tree work with the gun too:

| Skill | With a gun |
|---|---|
| Sharp Arrows, Black Blade | +5% bullet damage per rank |
| Quick Draw | shorter pause between bursts and faster reload |
| Taut String | bullets push the target |
| Piercing Bolts | bullets go through more enemies |
| Volley | every 3rd burst has 2 more bullets |
| Flame Arrows, Headshot, Hunter's Mark and other on-hit skills | same as with arrows |

Bullets also carry the skeleton variant's own effect: Slowness (stray), Poison (bogged), Weakness (parched) or Wither (wither skeleton).

To build with gun support, put the TACZ jar in `libs/` (it is not part of this repository). Without it, as on GitHub Actions, the mod still builds, with no gun support: release jars must be built with the TACZ jar present. `./gradlew -Ptacz runClientGameTest` runs the tests with it, and also needs the Forge Config API Port jar there.

## Configuration

`config/cmsj_pets.json` is created on first run with every default spelled out:

| Key | Meaning |
|---|---|
| `limits` | pets in the world (`in_world`) and owned (`owned`) per category |
| `hostile_capture_health` | health share a hostile mob must be at or below to be captured |
| `assist_share` | share of kill XP pets get for assists |
| `max_level` | level cap |
| `level_one_strength` | share of the vanilla mob's stats at level 1 |
| `level_growth` | strength gained per level, by collar tier |
| `revive_seconds`, `downed_seconds`, `knockout_minutes` | downed pets and recovery |
| `production_multiplier`, `cooldown_multiplier` | speed of production and of skill cooldowns |
| `pvp` | whether pets fight other players |
| `disabled_mobs` | mobs that cannot be captured |
| `min_health` | lowest health a pet is left with |

## Building

Requires JDK 25.

```
./gradlew build
```

The mod is `build/libs/cmsj_pets-1.0.0.jar`; the `-sources.jar` next to it is only the source code, for developers. Put the first one in the `mods` folder, together with Fabric Loader and Fabric API.

Other tasks:

```
./gradlew compileJava compileClientJava compileGametestJava   # compile only
./gradlew runClient                                            # dev client (username "Dev")
./gradlew runClientGameTest                                    # integration tests (about 6 minutes)
```

## Status

- Tested in singleplayer through the game tests. The mod is designed for multiplayer (pets belong to a player, the roster is per player), but a dedicated server has not been tested yet.
- Adding a pet means a `PetKind` class (`com.cmsj.pet.kind`), a skill tree and a profile in `data/cmsj_pets`, and its entries in the `passive` or `capturable` entity tags.

## License

[MIT](LICENSE)
