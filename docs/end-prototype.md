# End prototype — first geometry pass

Status: experimental branch, not accepted. Main v0.2.2 remains frozen. Minecraft 1.21.1 / NeoForge / Java 21.

## Design decisions from owner
- Every large outer island should have an inverted range, with mineral veins. Keep vanilla End structures separate where possible.
- Stasis explosions uncommon, not rare; top, lateral and angled underrange impacts. Excavated sphere with individually disconnected rotated shrapnel along outward trajectories, never material streams.
- Giant curled space whale skeletons, skull and downward/reversed tail, obsidian-to-end-stone gradients, internal ochre froglights. Place in central/outer void bands and high above outer islands. Harvesting variants should use character-scale purpur pillars, stairs, platforms, scaffolding and occasional rails.
- Ochre froglights for geology/organic forms; end rods for constructed forms. Silent Orreries and Fractured Halos remain independent families. Spectacle and traversal both matter.

## Implemented in v0.3.0 candidate
- Chunk-local hanging peak field on broad outer terrain, coherent warped mineral seams; central dragon island excluded.
- Spherical stasis cuts after underrange placement; deterministic separate shard solids and inverse source-space sampling. Source volumes are not a mass-conserving complete partition. Destination terrain clearance is sampled, not exhaustive; verify airborne silhouette.
- Procedural 300–600 nominal block body length, crescent spine, ribs, skull/jaws, pectoral digit rays and fictional mineralized flukes. Candidate rejected if sampled clearance or bone envelope fails. Gradient palette obsidian/blackstone/deepslate/tuff/white terracotta/end stone; ochre froglights. Actual projected size varies with curvature.
- Structure-reference chunk veto is conservative and can leave discontinuities. Does not guarantee exclusion of arbitrary modded structures. Do not alter vanilla city placement.
- Commands: /boreholes locate or teleport underrange, stasis_explosion, void_cetacean [radius]. End teleport spectator-only. Existing radius/history behavior retained.
- Fresh chunks only. No retrogen, no custom blocks.
- Deferred: harvesting infrastructure (flag only), Silent Orreries, Fractured Halos, refined large-island classification and placement density, gradient/art review, full visual/terrain validation. No loot or mobs.

## Visual acceptance
Test fresh End chunks, preferably in spectator. Compare multiple large islands, angled underside explosions (gaps between shards, visible source cavity and displaced veins), several whale poses from multiple angles (skull, ribs, tail, lighting, material progression, scale), city separation, and chunk boundaries. Do not merge until accepted.

## v0.3.1 targeted generation-cost revision
Owner reported very slow new End chunk generation with 117 FPS. No measured profiling baseline yet. Reuse immutable peak/blast/whale plans (including rejected sites), source-column profiles, and spatially indexed whale bones across chunks in bounded weak-world caches. Scan already-generated local terrain for underrange placement rather than regenerating noise for every column; source fragments and locators still use immutable base noise. This can differ where actual terrain differs from its noise prediction; exact equivalence is not asserted. No intended changes to formation sizes, densities, geometry formulas, gradients, or lighting. No shared Overworld/Nether generation changes. Build and in-game generation verification required.
