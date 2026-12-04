# Nether prototype v0.2.0
Status: experimental; no visual approval. End deferred. Overworld 0.1.9 remains the reference.

## Agreed designs
- Floating biological heart: identical shape for each selected size; polished blackstone and nether brick exterior; one seed-selected lower exterior lava source; either 3 gold blocks or 1 gold plus 1 ancient debris. Small 11x15x9, medium 19x23x15 (default), large 27x33x21. Prefer Basalt Deltas. No entities/custom blocks.
- Volcanic bridges: rock arches, endpoints can be exposed or buried; damaged variants allowed.
- Hell geodes: reuse the cenote field. Seeded roll per eligible placed/exposed quartz ore, default 40%, one air-side quartz block; irregular pattern. Usually partially lava filled.
- Colossal spines: much longer than Overworld ribs, larger vertebrae, very short broken rib stubs or absent ribs, partially buried; reuse shared tapered segment rasterizer.
- Preserve Overworld candidate bounds, RNG, geometry, material and placement policy; no retrogen.

## Prototype defaults (provisional)
- 65% candidate roll per 512-block cell for heart/geode/bridge, per 1024-block cell for spine, before terrain filtering. Each family's candidates independent, bounds remain within cells.
- Hearts: Basalt Deltas preferred; 18% acceptance elsewhere; loot split 50/50; one lower-surface lava source, vanilla flow. Fixed orientation and palette.
- Geodes: radius 18–28, 75% lava variant, lava below center by 35% radius; quartz ore roll 44% on eligible shell sites; blackstone/basalt shell. Existing fluids and protected blocks retained. Growth checks actual ore inside the generating chunk and predicts shell ore across chunk boundaries. Existing fluids/protected blocks at boundaries can suppress predicted supports; visual verification needed.
- Bridges: span 65–160, arch rise 13–21; 33% damaged (central gap); center is sampled near lava sea elevation, one endpoint must sample solid base rock; the other can bury or terminate freely. No guaranteed traversability or lake verification yet.
- Spines: 250–500 blocks, about 20–38 separate transverse vertebrae, roughly 14–24 block width, sinuous axis, short stubs; bone and calcite; no glow. Actual exposure depends on terrain; no guarantee that all segments are visible.
- Common configuration: config/boreholes-common.toml: heartSize = SMALL/MEDIUM/LARGE, quartzGrowthChance = 0.40, geodeLavaChance = 0.75. Change only before generating new regions; changing worldgen configuration can produce seams.
- Use a fresh Nether. In spectator mode run /boreholes teleport nether_heart, hell_geode, volcanic_bridge, nether_spine [radius in chunks]. /boreholes locate uses same planner; predicts centers not exact safe arrival, assumes feature enabled. Teleport is spectator-only.
- No Nether-specific structure avoidance or ore reconstruction yet; raw generation and natural-block replacement preserve bedrock, existing fluids, ancient debris and block entities. Later vanilla features can intersect formations.

## Acceptance
Compile and tests; dedicated server launch; locate each family; inspect heart silhouette/loot/lava, all sizes, geode wall and growth, dry/filled forms, intact/damaged arches, spine length and seams. Compare fresh same-seed Overworld against 0.1.9 and confirm no unintended changes. Benchmark only after visuals.
