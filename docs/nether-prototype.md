# Nether development history (v0.2.0–v0.2.2)
Historical notes: superseded by the accepted [Nether baseline](nether-baseline.md). Earlier experimental defaults and pending checks below are historical, not current release instructions.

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

## v0.2.1 visual feedback revision

- Geodes: nominal diameter 26–40; preserve pre-existing air in shell; clustered ore probability (approximately 27% before terrain filtering); quartz growth default 20%, actual same-chunk ore support required. No cross-chunk protrusions when support is across the boundary. Keep 75% partially lava-filled variants. Existing 0.2.0 config files may retain the old 0.40 setting; change to 0.20 manually before generating new terrain.
- Spines: retain 250–500 block length, now true repeated mathematical thoracic vertebrae with flattened centrum, neural arch, subtractive canal, swept spinous process and lateral processes. 75% short rib-stub chance per side; narrow lower connections. Bone/blackstone primary palette, gilded blackstone dorsal accents and occasional underside lava. Canal geometry does not excavate surrounding terrain in buried segments.
- Forsaken Causeway replaces volcanic bridges: shoreline-launched, rising 22–48 block deck, 7/9/11 width, patterned red Nether bricks, polished blackstone, slabs, Nether brick fences, basalt. Incomplete and damaged variants, 3x3 piers to rock and two orphaned piers following missing span. Site test: continuous perpendicular 51-block lava diameters and a 5-block grid over the same area, with deck clearance and centerline lava verified. Does not guarantee every point inside the square is lava. Locator now targets shore anchor; `volcanic_bridge` remains an alias. Bounded immutable site cache avoids repeated noise queries; no Overworld changes. Actual generation, geometry, lava flow and site frequency require validation.
- Heart geometry, placement and treasure unchanged. No End changes. Fresh chunks required.

## v0.2.2 visual feedback and command consolidation

- Hearts visually accepted as-is. Causeway design unchanged; no further physical design changes requested. Spine anatomy, including the walkable canal, remains unchanged. The canal lining is an expanded elliptical mask two blocks outward, applied only to existing vertebral voxels. Remaining body uses 50/50 seeded bone/regular blackstone patches; gilded caps are 1–3 blocks deep on dorsal process tops; connector line is axis-oriented basalt. Existing underside lava logic remains.
- Geode lake contact is predicted from sampled immutable base columns continuous to the Nether lava sea. When connected, the cavity fills to at least the external sea surface (completely submerged below that level); dry/partial variants remain in isolated terrain. Existing fluids stay except supported quartz protrusions may occupy a lava voxel inside the connected cavity. Detection is sampled, not exhaustive; later carvers/modded terrain can change connections. Existing quartz density, sizes and default 20% growth unchanged.
- Commands: only `/boreholes locate <kind> [radius]` and `/boreholes teleport <kind> [radius]` plus exact coordinates as a form of teleport. Radius now in blocks, 51–16384, default 8192. Exclude centers within 50 horizontal blocks. Per-player, per-dimension, per-kind and per-action recent history (last 128), resets on reconnect/server restart; locate does not consume teleport results. Exact coordinates from clickable locate use the same teleport handler; Nether remains spectator-only, Overworld retains safe landing policy. Removed arrive and volcanic_bridge. Existing audit scripts using radius in chunks must be updated. Worldgen unaffected in Overworld. Fresh Nether required for material/fluid changes.
