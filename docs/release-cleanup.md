# Three-dimension consolidation — v0.3.10

Baseline: accepted End prototype commit `445794cb0fd4f0a7860f5c2e4e745d6850a12469`; prior production main `80c391b22bcc39007441a2d4966740c574fddc28`. The End branch was 13 commits ahead and zero behind. All historical production branches were ancestors; audit branches contain intentionally separate historical profiling/smoke scripts, not unmerged gameplay. Retain Git history and audit branches as evidence, not runtime code.

## Cleanup scope

- Inventory of complete tracked tree (not truncated): only intentional binary was Gradle wrapper JAR. No checked-in generated worlds, build outputs, mod JARs or IDE caches identified.
- Lightweight scan across all 62 Java source/test files for obvious unused imports, debug prints, TODO/FIXME, template placeholders and client-only package imports. This is not a full semantic static-analysis or security audit.
- Removed superseded v0.3.7 rectangular-deck comparison implementation from HarvestSite, keeping the exact v0.3.9 city-only path and its random inputs. Historical implementation is in Git. Tests continue to require deterministic plans, ten station gates, eleven room access points, all-gate reachability, native wall preservation, materials, ladder continuity and furnishings.
- Removed unused imports, corrected stale cache documentation, removed prototype language in teleport messages, consolidated current README and moved older version notes to historical docs. Cleaned template metadata and example dependency comments, preserved license identity and included original template attribution.
- Expanded ignores and text/binary rules. Added a CI distributable archive verification script. No changes to dependencies, dimension bounds, formation placement, geometry formulas, palettes or caches. No new optimization project.
- No bulk reformatting of accepted algorithms; this minimizes regression noise. Large HarvestSite builder and compact legacy formatting remain potential future maintainability improvements; further structural decomposition would warrant dedicated regression work.

## Release gate

Require successful Gradle build, existing JUnit tests and archive verification on cleanup commit before advancing main. The CI logs are the authoritative build evidence. Visual acceptance and runtime verification limits are documented in each dimension baseline.
