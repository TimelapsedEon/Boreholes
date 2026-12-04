# Overworld completion and dimensional handoff

**Status: complete — accepted by project owner, December 4, 2026.**

## Immutable reference

- Tested release: Boreholes & Cenotes v0.1.9.
- Minecraft 1.21.1, NeoForge 21.1.242, Java 21.
- Tested production commit: `b3c7078dcc4aa7e855d781e22ca02f03cf9cda20`.
- Installable artifact: `boreholes-0.1.9.jar`.
- JAR SHA-256: `7d0345d8b3bfec9587bfdfaee0a03f3b154e5b06d3823135c03fa446febbc01a`.
- [Successful build](https://github.com/TimelapsedEon/Boreholes/actions/runs/47267429817); [artifact](https://github.com/TimelapsedEon/Boreholes/actions/runs/47267429817/artifacts/15808803811).
- [Baseline profiling](https://github.com/TimelapsedEon/Boreholes/actions/runs/47263960069), [paired regression](https://github.com/TimelapsedEon/Boreholes/actions/runs/47267534216), [regression evidence](https://github.com/TimelapsedEon/Boreholes/actions/runs/47267534216/artifacts/15810436799).
- GitHub Actions artifacts have finite retention; retain a local copy of the verified JAR and evidence.

## Accepted feature set

- Angled single and grouped boreholes, giant vertical shafts, ordinary and giant cenotes, weathered surfaces, cave intersections, exposed ore pockets and aquifer behavior.
- Impact craters, dry and lava calderas, tepuis with hybrid terrain deformation, biome-sensitive strata and secondary ore reconstruction.
- Colossal procedural ribcages with dorsal, lateral, ventral and hillside poses, variable dimensions, weathering, broken/missing ribs, bone/calcite/diorite transitions and pearlescent froglight cores.
- Structure integration preserving excavated voids and accepted emergent interactions.
- Operator locate/teleport commands, arrival behavior and displaced-mouth search coverage.
- Bounded terrain-query memoization, without caching individual formation geometry or generated block states; JVM fallback `-Dboreholes.disableTerrainCache=true`.

## Measured verification

The original headless profiling audit identified base-terrain queries as the dominant sampled cost, not skeletal reconstruction. The v0.1.9 regression used seed 123456789, six fixed regions, 121 requested chunks each, four fresh dedicated servers in ABBA order, Java 21, a 4 GB maximum heap and four logical processors exposed to the JVM. No additional mods were included.

Mean seconds per region:

| Region | v0.1.8 | v0.1.9 |
|---|---:|---:|
| Tepui | 45.56 | 35.96 |
| Ribcage | 21.38 | 11.89 |
| Caldera | 41.51 | 32.23 |
| Crater | 28.01 | 24.55 |
| Giant shaft | 22.02 | 18.44 |
| Giant cenote | 16.74 | 14.24 |
| Total | 175.21 | 137.32 |

Combined time reduced approximately 21.6%. Every tested region improved in both paired trials. Compilation, automated tests and dedicated-server regression execution succeeded.

Semantic block-state comparison covered 17,424 corresponding section positions across all four trials: 16,694 identical in all trials, 654 variable within at least one version, 76 repeatably different between versions. Strict block-state equivalence was not established; the section hashes alone cannot identify the cause or distinguish geometry from environmental differences. This is an explicitly accepted remaining uncertainty, not a claim of exact equivalence. The owner accepted closure of the Overworld phase; no separate post-optimization screenshot validation is recorded here.

The tests cover one seed and six selected regions, not all worlds, generator configurations or modpacks. No retrogen; locate predictions can refer to previously generated areas without formations.

## Next development phase

Nether and End development will be undertaken separately. No dimensional designs or implementation have been approved in this completion record. Preserve Overworld procedural diversity, locations, rarity, geometry, materials, ore rules, weathering and environmental interactions. Keep the tested Overworld engine as the reference; no speculative optimizations, broad caching redesigns or additional optimization cycles unless a concrete defect or demonstrated bottleneck warrants revisiting the decision. Design new dimensional formation behavior explicitly rather than assuming Overworld rules transfer.

The diagnostic audit branches are separate from production and should not be merged wholesale into the release branch.

## Combined release handoff (December 4, 2026)

The Overworld reference remains v0.1.9. The owner visually checked Overworld ribcages during Nether development and reported no variation. The v0.2.2 combined build shares skeletal math extracted from the original implementation and updates command navigation across both dimensions; no intentional Overworld formation geometry, placement, rarity, weathering or material changes. Exact block-state equivalence for the combined build has not been established. See [Nether completion and handoff](nether-baseline.md). Both dimensions are frozen for the next, separate End development phase.
