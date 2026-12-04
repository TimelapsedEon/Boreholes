# Nether completion and dimensional handoff

**Status: complete — accepted by project owner, December 4, 2026.**

## Reference

- Combined release: Boreholes & Cenotes v0.2.2, Minecraft Java 1.21.1, NeoForge 21.1.242, Java 21.
- Approved gameplay implementation: `8bf673352c2971c98afa57d0739a3f750b800bd3`.
- One installable `boreholes-0.2.2.jar` includes Overworld and Nether. No separate dimensional packages. No End generation.
- [Successful approved build](https://github.com/TimelapsedEon/Boreholes/actions/runs/47418908422); [approved artifact](https://github.com/TimelapsedEon/Boreholes/actions/runs/47418908422/artifacts/15884133755).
- [Dedicated-server smoke test](https://github.com/TimelapsedEon/Boreholes/actions/runs/47418984581), audit commit `1deae56f29f54da88554c1a9abc3bdd2b7d8af28); [test evidence](https://github.com/TimelapsedEon/Boreholes/actions/runs/47418984581/artifacts/15883884412). Artifact retention is finite.

## Accepted feature set

| Formation | Frozen design |
|---|---|
| Floating hearts | Fixed size-selectable anatomy and treasure, Basalt Deltas preference, underside lava. Accepted unchanged. |
| Hell Geodes | Nominal 26–40 block diameter; naturally breached shell, clustered quartz ore, 20% supported growth default, isolated dry/partial pools and external lava-sea fill for submerged cavities. |
| Colossal spines | 250–500 blocks, anatomical vertebrae, broken rib stubs, walkable spinal canal, two-block polished-blackstone lining, remaining bone/blackstone patches at 50/50 nominal probability, gilded dorsal caps 1–3 blocks deep, basalt connections, occasional underside lava. |
| Forsaken Causeways | Shoreline-anchored rising masonry, width 7/9/11, deck 22–48 blocks, patterned red Nether bricks, Nether brick fences, polished blackstone, polished blackstone slabs and basalt, incomplete/ruined variants, supporting and orphaned piers. |
| Navigation | Unified locate/teleport commands, 50-block horizontal exclusion, recent search history, radius measured in blocks (default 8192), clickable exact-coordinate teleport, Nether spectator-only. Removed arrive and volcanic_bridge. |

## Verification and acceptance

- Owner visually accepted all four Nether families and the v0.2.2 revisions. Reported no visual or systemic lag on any tested Nether version.
- Owner visually checked Overworld ribcages during Nether development and reported no variation.
- Gradle build and automated tests passed. Dedicated server startup and smoke generation for all four Nether families passed, including causeway masonry, spine material checks and next-nearest locator exclusion. Smoke test is not exhaustive visual or performance validation.
- **Formal Nether benchmarking waived** by owner decision: practical gameplay testing showed no performance issue and no demonstrated bottleneck justified further profiling or optimization. No quantitative Nether performance claim is made.
- Overworld v0.1.9 measured reference remains in [overworld-baseline.md](overworld-baseline.md). Shared skeletal math was extracted during Nether development; exact block-state equivalence for all Overworld generation was not established. No intentional change to accepted Overworld formation generation.

## Known limitations

- Fresh chunks required; no retrogen. Existing prototype configuration may retain old quartz growth value; accepted default is 0.20.
- Causeway lake footprint and geode lava connectivity use sampled immutable terrain. They do not exhaustively validate the full lake or later vanilla/modded fluid connections.
- Quartz growth across chunk boundaries is omitted when actual ore support cannot be verified locally. Later vanilla/modded features may intersect formations. Buried spines do not excavate surrounding terrain to expose the canal.
- Locator predictions assume feature enabled and compatible noise-based terrain; not guaranteed safe/visible geometry on existing chunks or custom generators. Nether teleport is spectator-only.
- No dedicated Nether quantitative performance benchmark or exhaustive Overworld block-state comparison for v0.2.2.

## Handoff

Freeze accepted Overworld and Nether designs, placement, material rules, rarity, fluid behavior and navigation. The next development phase concerns the End only. Reopen accepted features only for demonstrated defects or explicit owner-directed revisions.
