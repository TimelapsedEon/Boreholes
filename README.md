# Boreholes & Cenotes

A NeoForge world-generation mod adding monumental geology, colossal fossils and ancient constructions to all three vanilla dimensions.

**v0.3.10 — consolidated three-dimension release.** Minecraft Java 1.21.1 · NeoForge 21.1.242 or compatible later 21.1.x · Java 21.

## Install

Download the ZIP artifact from a successful [main build](https://github.com/TimelapsedEon/Boreholes/actions/workflows/build.yml?query=branch%3Amain), extract `boreholes-0.3.10.jar` and place it in the mods directory. Remove older Boreholes JARs. Install on the server and client as applicable. No additional mod dependencies beyond NeoForge.

Generation affects **new chunks only**. Back up existing worlds before upgrading; no retrogen is provided. Previously generated prototypes retain their old formations.

## Formations

| Dimension | Features |
|---|---|
| Overworld | Single, grouped and giant boreholes; ordinary and giant cenotes; impact craters; dry and lava calderas; tepuis; colossal ribcages. |
| Nether | Floating hearts; Hell Geodes; colossal spines; Forsaken Causeways. |
| End | Mineral-veined underranges; obsidian-core stasis explosions; giant free-floating cetaceans; vertically curled cetacean harvesting settlements with native End City architecture; Silent Orreries with iron nuclei inside obsidian; Fractured Halos. |

The End uses bounded plan caches, chunk-local generation, sparse terrain clearance for harvesting settlements, and shared landmark spacing for Orreries and Halos. Vanilla dimensional height is unchanged. Harvest camps use installed vanilla structure components, not redistributed template NBT.

## Commands

Operators (permission level 2) can use:

```text
/boreholes locate <kind> [radius]
/boreholes teleport <kind> [radius]
/boreholes teleport <x> <y> <z>
```

Radius is in blocks: default 8192, range 51–16384. Search excludes centers within 50 horizontal blocks and recently visited results according to the existing command history. Locate coordinates are clickable. Nether and End teleportation requires spectator mode. Overworld teleportation uses safe arrival checks.

| Dimension | Accepted kind arguments |
|---|---|
| Overworld | `any`, `shaft`, `giant_shaft`, `cenote`, `giant_cenote`, `crater`, `caldera`, `caldera_dry`, `caldera_lava`, `tepui`, `ribcage`, `ribcage_dorsal`, `ribcage_lateral`, `ribcage_ventral`, `ribcage_hillside` |
| Nether | `nether_heart`, `hell_geode`, `nether_spine`, `forsaken_causeway` |
| End | `underrange`, `stasis_explosion`, `void_cetacean` (both variants), `cetacean_free`, `cetacean_harvest`, `silent_orrery`, `fractured_halo` |

Predictions assume compatible noise-based terrain and enabled features. They can point to old chunks, protected structures or locations affected by other mods.

## Configuration

- NeoForge common config: `heartSize` (SMALL/MEDIUM/LARGE, default MEDIUM), `quartzGrowthChance` (0.20), `geodeLavaChance` (0.75). Existing configs retain their saved values.
- Overworld excavation source probability defaults to 0.003 in `data/boreholes/worldgen/configured_carver/excavation.json`; biome modifiers and configured/placed features can be overridden through datapacks.
- End geometry and placement parameters remain code constants. There are no custom blocks or items.
- Diagnostic fallback `-Dboreholes.disableTerrainCache=true` bypasses the shared base terrain-query cache; it does not disable the independent End plan cache.

## Build and verify

Use Java 21 and the checked-in Gradle wrapper.

```sh
./gradlew build
python3 scripts/verify_jar.py
```

On Windows use `gradlew.bat build` and Python 3.11 or newer for the packaging check. CI runs JUnit tests and verifies the distributable JAR, including its metadata, resources, all three dimensions, and absence of common development artifacts. Artifacts have finite retention.

## Release records and limitations

- [Overworld acceptance and measured regression](docs/overworld-baseline.md)
- [Nether acceptance and dedicated-server smoke tests](docs/nether-baseline.md)
- [End acceptance and limitations](docs/end-baseline.md)
- [End development history](docs/end-prototype.md)
- [Historical Overworld development notes](docs/development-history.md)
- [Consolidation and cleanup record](docs/release-cleanup.md)

The accepted visuals and practical performance do not imply exhaustive compatibility or identical generated blocks across every seed. Harvest paths have automated model-level continuity tests; actual Survival traversal and loot behavior across generated specimens remain unverified. Sampled site clearance and structure-reference protections cannot guarantee no interactions with later vanilla or modded features.

Mod metadata retains the author's All Rights Reserved designation. Original NeoForge template portions retain their [MIT attribution](TEMPLATE_LICENSE.txt).
