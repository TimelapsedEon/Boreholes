# Historical development notes

Archived pre-consolidation README from v0.3.9. Version numbers, commands, pending work and download links below are historical; use the root README for the current release.

# Boreholes & Cenotes

**End development branch only:** v0.3.9 is the complete experimental End lineup with template-first End City harvesting settlements, not the approved main release. See [End prototype scope](end-prototype.md).

Minecraft Java 1.21.1 / NeoForge 21.1.242 / Java 21. **Version 0.2.2 — completed Overworld + Nether baseline.** One JAR contains both dimensions. See [Nether completion and handoff](nether-baseline.md) and the [historical Nether development notes](nether-prototype.md).

The Overworld and Nether feature sets are complete and frozen by the project owner. The End is deferred to a separate development phase. See [Overworld completion and handoff](overworld-baseline.md) for the acceptance decision, measured performance, known limitations and scope of the next development phase. The historical version notes below describe individual revisions; earlier pending-work statements are historical, not current release blockers.

## Current release — installation and commands

Install the single `boreholes-0.2.2.jar` from a successful main-branch build in the mods folder (client and server as applicable). Remove older Boreholes JARs. Generation applies only to new chunks; no retrogen. Existing prototype configs may retain `quartzGrowthChance = 0.40`; set it to the accepted 0.20 if desired.

Nether formations: floating hearts, Hell Geodes, colossal anatomical spines and Forsaken Causeways. Hearts have fixed size-selectable models and hidden treasure. Geodes preserve cavern breaches and account for external lava. Spines retain walkable canals, polished blackstone linings, bone/blackstone anatomy, gilded dorsal tips and basalt connections. Causeways rise from lava-lake shores with patterned masonry and abandoned columns.

Current operator commands (supersede historical syntax below):
- `/boreholes locate <kind> [radius]` and `/boreholes teleport <kind> [radius]`.
- Radius in blocks, default 8192, allowed 51–16384. Exclude centers within 50 horizontal blocks and recent per-player results. Clickable locate coordinates use the exact-coordinate teleport form.
- Nether kinds: `nether_heart`, `hell_geode`, `nether_spine`, `forsaken_causeway`. Nether teleport requires spectator mode. Overworld retains its safe arrival policy.
- Removed `arrive` and `volcanic_bridge`.

## Overworld features

Adds rare weathered geological excavations, impact craters, dry and lava calderas, tepuis and colossal ribcages to newly generated Overworld terrain.
- Single cylindrical boreholes, 10–24 blocks in diameter.
- Groups of three parallel shafts, 18–22 blocks across and roughly 25 blocks apart.
- Rise/run ratios of 2:1, 1:1 and 1:2; axis depth 40–85% toward the world bottom. Shallower slopes are steepened when necessary to keep horizontal reach under 94 blocks; vertical fallback at extreme elevations.
- Spherical cenotes, 32–56 blocks across, surface openings and greater moss/vine density.
- Existing noise-cave bias for cenotes, with isolated chambers allowed. Legacy cave intersections are incidental.
- A vanilla-compatible AIR-stage carver before ore placement. Normal ore generation is untouched; rare additional visible ore pockets occur on formation walls only.
- Vanilla aquifer and replaceable-block behavior; bedrock and existing chunks are not excavated.
- Chunk-local decoration uses vanilla moss, mossy cobblestone and vines. No custom blocks or items.

## Configuration

The configured carver JSON in `data/boreholes/worldgen/configured_carver/excavation.json`
controls source-chunk probability (default 0.003, around one candidate per 333 chunks before filtering).
The biome modifier `data/boreholes/neoforge/biome_modifier/add_excavation.json` targets Overworld biomes.
Override either with a datapack. Shapes, dressing and depth are first-pass constants.

## Build and testing

Run `./gradlew build` (Windows: `gradlew.bat build`). Download successful JAR artifacts from Actions.
Geometry tests cover slopes, bounds, seed determinism, form variety, and cave bias.

## In-game acceptance

Use a new world; for rapid exploration a test datapack may increase probability to 0.03.
1. Launch with no registry/mixin errors; create a new world.
2. Explore several hundred blocks in creative/spectator mode. Find isolated shafts, parallel triples, and cenotes.
3. Check that each shaft remains continuous across chunk borders, including across different generation orders.
4. Inspect weathering, moss and vines, cave intersections, ore exposure and aquifer behavior.
5. Compare terrain generation times against the same seed without the mod; check hills, coastlines, and structures.
6. Confirm dedicated server startup and generation.

Limitations: no guaranteed cave intersection, no structure avoidance beyond normal carver behavior; vegetation placement avoids accessing adjacent chunks, so visible border effects should be evaluated. Custom generators that bypass vanilla carvers are not supported. Runtime and performance require in-game validation.

## v0.1.1 commands and ore exposure

- `/boreholes locate cenote [radius]`, `/boreholes locate shaft [radius]`, `/boreholes locate any [radius]`: operator-only, radius in chunks (default 64, maximum 256). Replays the biome's configured carver order and seed; returns a predicted entrance and approximate distance without loading chunks. Searches outward by chunk rings, not a guaranteed globally nearest formation. Predictions may differ on terrain affected by structures, changed datapacks or other mods. Previously generated chunks are not altered.
- Sparse deterministic 3-block-cell ore pockets on exposed stone/deepslate inside the weathered shell. Common ores predominate; diamond limited to Y <= -16, other ores have broad depth bands. These are additional local ores, not a global air-exposure rule change. Existing formations are not retroactively populated.
- Test both locator types against fresh chunks and compare exposed ore density with v0.1.0. In-game integration is not yet verified.

## v0.1.2 deep and giant formations

- Normal shafts target 40–85% of local surface-to-world-bottom distance. All members of a parallel group retain one common inclination; choose a steeper slope if the originally chosen slope would exceed the 94-block reach. Extreme elevations can require vertical shafts.
- 2.5% of single-shaft candidates become giant vertical boreholes, 54–60 blocks diameter before weathering, axis depth 60–100%. 15% of these explicitly target the world bottom; bedrock remains intact and vanilla lava/aquifers remain active.
- 3% of cenote candidates become giant cenotes, 104–120 blocks nominal diameter, bounded by 128 blocks including erosion. Slight vertical flattening and stronger large-scale weathering, more vegetation, full vanilla aquifer/lava processing, and a supplemental low water basin in available air. Water may spill into adjacent caves; aquifer barriers, existing lava, and solids are preserved, so final lake shape and size depend on the terrain.
- `/boreholes locate giant_shaft [radius]` and `/boreholes locate giant_cenote [radius]` default to a radius of 192 chunks; all commands support a maximum of 256 chunks. Rare searches can be more expensive and are approximate.
- Generate a fresh test world: the changed depth and rare variant selection can cause seams with chunks generated by older versions. No retrogen. In-game verification of giant geometry, fluid settling, locator accuracy and performance remains required.

## v0.1.3 surface formations (experimental)

Three landforms in two new families, independent of existing excavation selection:
- Impact crater: nominal 88–140 block diameter, 12–24 block depression, 7–15 block ejecta rim; broad shallow bowl.
- Caldera: nominal 140–192 block diameter, 25–40 block central depression, 20–38 block raised ridge. Half of candidates include a central lava pool, half do not deliberately place lava.
- Tepui: nominal 110–170 block diameter, 40–72 block elevation, flat-to-undulating grass-capped summit and steep stone cliffs.
- Weathered outlines, approximate dimensions. Each 512x512 block grid cell has a 45% surface candidate chance, equally split among types, before elevation eligibility. One isolated candidate per cell. Center must be above sea level with sufficient vertical room. Formation feature edits only its own chunk during raw_generation (after carving, before ores and vegetation); no cross-chunk edits.
- `/boreholes locate crater`, `/boreholes locate caldera`, `/boreholes locate tepui` predict centers within the same optional radius in chunks. Commands predict grid candidates and assume the standard biome modifier is enabled.
- First-pass material palette, no explicit biome remapping, no guaranteed structure avoidance; non-natural materials in affected columns are skipped. Overlaps with earlier carvers/structures, changes in biome eligibility, fluid interactions and underground continuity need in-game inspection. Use newly generated terrain, preferably a fresh world.
- Existing borehole/cenote code and probabilities unchanged; their aquifer barrier issue is intentionally not addressed in this version.

Acceptance: locate each type; inspect full rim, dry/lava variation, summit vegetation, chunk boundaries, nearby caves/structures, and worldgen cost. Confirm existing formation commands and generation still work.

## v0.1.4 surface-generation fixes

- Impact craters now accommodate local terrain, then apply a bowl and local ejecta uplift. The rim rises 4–9 blocks; radius and depression ranges remain unchanged. Outer rim heights are bounded relative to the original local ground rather than the center height.
- Removed the whole-column veto on non-natural blocks. Terrain shaping replaces blocks in new chunks within the transformation only, preserves bedrock and deeper caves, clears obsolete protrusions and stabilizes the top three blocks where a cut intersects a cave. No existing world edits or retrogen.
- Reject surface-structure starts whose bounding boxes overlap eligible surface formations with the feature enabled. Underground structures remain enabled. This may reject a structure conservatively even if only its bounding box overlaps; modded structures using other generation steps are not excluded.
- Surface locator default radius is now 192 chunks (3072 blocks); maximum remains 256. Grid cells and independent X/Z jitter unchanged. Added tests for offset diversity, local-relative rim heights and footprint intersections.
- Caldera and tepui geometry unchanged for controlled comparison. Existing borehole/cenote logic unchanged. Test a fresh world, preferably with the previous seed for direct comparison. Build and in-game verification are distinct; verify structures, summit holes, interior spikes, rim height, locator predictions and generation performance.

## v0.1.5 test-driven refinements

- Caldera and tepui eligibility uses nine deterministic noise-surface samples (center plus eight surrounding points). Shared by generator, locator, and surface-structure exclusion. Calderas require elevated terrain and meaningful relief; tepuis require moderately even land, excluding steep mountain slopes and very high plateaus. Candidate grid/seed/coordinates are unchanged; rejected candidates are no longer located.
- Caldera rims use locally relative uplift with coherent mineral patches; lava variants excavate a secondary sloped basin and place source lava to one common elevation, bounded by a higher solid shore. Existing adjacent fluids can still interact. Dry variants add no lava.
- Ordinary tepuis rise 25–50 blocks above the sampled surrounding reference instead of the center. Five percent retain the previous 40–72 block rise range; all receive broader foothills, angular cliff variability, coherent rock patches, and irregular summit height noise.
- Giant vertical boreholes force a roughly 14–16-block-wide central route through replaceable aquifer barriers, even when already masked; retain the aquifer-selected liquid or air, preserve bedrock and peripheral shelves. Later structures/features or non-replaceable blocks may still intersect the route. Normal shafts and both cenote variants are unchanged.
- End-of-biome-decoration cleanup of unsupported bushes (including grasses, flowers, saplings and double plants), snow layers and vines within eligible surface formations, with vanilla postprocessing for surviving decorations. This is limited to new worldgen; subsequent neighbor/modded feature placement is still a potential interaction to inspect.
- Impact crater shape unchanged. Colossal ribcages deferred until these fixes are validated.
- Same seed, fresh world recommended. Inspect giant shaft core and fluid interaction, caldera eligibility and lake shoreline, tepui proportions, and floating vegetation across the surface forms. Compile/tests do not substitute for in-game validation.

## v0.1.6 hybrid terrain and geology

- Preserves v0.1.5 placement, probability, eligibility, target heights and pool geometry. Uplift physically relocates a bounded upper cap (impact 16, caldera 32, tepui 26 blocks), fills the space beneath with warped coherent strata and preserves natural cap materials where suitable. Steep surfaces expose rock rather than dirt/grass striping. Cut columns retain exposed original geology; only the shallow unstable cap is rebuilt. No full-depth geological simulation.
- Geology subsystem recognizes sampled terracotta and sandstone host materials; ordinary rock layers use stone, andesite, diorite and granite. Calderas also include basalt/tuff. Native stone/ore features still run normally.
- Secondary ore reconstruction runs at the end of biome decoration, using a temporary chunk-local description of uplifted columns. Samples actual generated rock/ore below the rewritten interval, maps source occurrences upward, adds only the per-type density deficit and never replaces existing ores. Vanilla deepslate ores map to stone variants; modded ores require the conventional stone-host tag. Only stone-replaceable destinations are eligible. This is conservative replication, not a second execution of every registered ore feature; sparse or incompatible samples may underfill. Neighbor decoration after this pass can still affect final distributions; no cross-chunk writes or forced loads.
- Surface-structure placement snapshots existing air/fluid inside predicted borehole/cenote geometry and above real surface mouths, then restores those voxels after the structure is placed. This preserves shelves, aquifers and village portions outside the void; underground structure placement is unaffected. Only surface-step structures are intercepted. Prediction uses the existing source-chunk locator rules and may miss custom generator integrations.
- Added caldera_lava and caldera_dry locator filters. Colossal ribcages deferred. Fresh world required for comparisons. In-game verification and worldgen profiling remain necessary; no performance claims without measurements.

## v0.1.7 colossal fossils and locator QoL

- Independent 768-block cell placement for colossal ribcages. 42% candidate chance before terrain filters; desert and badlands preferred, other land accepted at 48% of that rate. Existing formation placement and geometry are unchanged. Eligible additive landforms exclude overlapping fossil candidates; boreholes and cenotes may still intersect them.
- Procedural common skeletal axis with 6–10 nominal rib pairs, 60–100 block length, 45–65 block maximum width and 30–37 block vertical radius. Dorsal 45%, lateral 40%, ventral 10%, hillside 5% before terrain filtering. Shared yaw, roll and pitch; varying rib length/thickness, occasional broken or missing ribs, separate vertebrae. Burial follows the natural terrain rather than cutting a flat platform. Material transitions use height-relative bone/calcite/diorite with coherent warp and small blended boundaries. Bone axis follows local segment direction.
- Every second distinct centerline voxel of each rib is designated glowstone. The centerline phase is evaluated for the entire rib regardless of chunk; breaks may expose glowstone. Existing caves, fluids and non-geological blocks are preserved. No separate lore, mobs, skulls or loot tables.
- /boreholes locate ribcage, ribcage_dorsal, ribcage_lateral, ribcage_ventral, ribcage_hillside; /boreholes teleport <kind> uses the same predictor. Clickable locate coordinates run the permission-checked arrival command. Creative is put into flight and spectator/creative arrive above the candidate; survival tries dry supported landings. Search radius is in chunks, max 512. The existing any filter retains excavation-only meaning. Excavation locator now searches beyond the first occupied ring when necessary to find a nearer displaced mouth. Existing-world predictions can refer to ungenerated content; use fresh chunks or a fresh test world.
- No changes to the hybrid geology or existing formations. Runtime tests and final code audit remain outstanding.

## v0.1.8 fossil core tuning

- Replaces glowstone with pearlescent froglight. Retains three of every five previously designated alternating centerline positions (30% of all centerline steps versus 50% previously). Stable phase and chunk-independent placement remain unchanged. Actual exposed block counts and illumination vary with burial, taper, and overlaps; the 60% target applies to candidate core placements, not measured light output.
- No changes to rib dimensions, poses, placement rules, terrain generation, geology, or locator/teleport commands. Test in newly generated chunks or a fresh world; existing blocks are not migrated. Performance audit remains deferred until visual acceptance.

## v0.1.9 targeted optimization

- Memoizes identical OCEAN_FLOOR_WG base-height queries and immutable air flags from base columns, scoped to weak RandomState identity and generator identity plus height bounds and coordinates. Each context has bounded caches (32,768 height entries, 512 air columns; at most 16 contexts). Concurrent misses may repeat a computation; no generator call runs under a cache lock. No live chunks, formation plans, geometry, RNG or actual generated block states are cached. For custom generator compatibility, `-Dboreholes.disableTerrainCache=true` restores uncached queries.
- Excavation locator visits each ring perimeter directly in its previous traversal order; searches two extra source rings for displaced mouths, while retaining the requested distance filter. The locator can return different results due to corrected coverage; terrain-query reuse is intended to preserve generator output.
- Existing formation parameters, block placement, structure and fluid policies, ore rules and fossil geometry are unchanged in source. Headless regression completed successfully, with improved generation times across all six tested regions. Exact block-state equivalence was not established; see the completion record.
