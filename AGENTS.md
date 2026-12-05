# Repository guidance

## Target

- Minecraft Java Edition 1.21.1
- NeoForge 21.1.x
- Java 21
- ModDevGradle

## Required checks

Run `./gradlew build` and `python3 scripts/verify_jar.py` before merging to `main`. If using remote CI, require its successful build and packaging check first. Add focused JUnit tests for logic that can be tested without launching Minecraft. Keep the project loadable on a dedicated server unless a feature is intentionally client-only.

## Design expectations

- Prefer small, cohesive classes and data-driven definitions over large registries or repeated hardcoding.
- Keep registration code separate from gameplay behavior.
- Keep client-only imports and event handlers in explicitly client-only classes.
- Use deferred registers for registry content.
- Put translatable user-facing text in language JSON files.
- Preserve vanilla and NeoForge compatibility where a standard hook exists.
- Do not commit generated run directories, IDE metadata, build output, or secrets.


## Release maintenance

Keep the mod ID, resource namespaces, metadata and README version aligned. Preserve accepted world-generation math and random sequences during cleanup. Archive historical experimental implementations in Git rather than retaining alternate production paths. Document new behavior and remaining verification in the dimension baselines.

