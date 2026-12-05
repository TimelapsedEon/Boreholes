"""Validate the built Boreholes distributable without launching Minecraft."""
from pathlib import Path
import json
import sys
import tomllib
import zipfile

ROOT = Path(__file__).resolve().parents[1]


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def main():
    props = dict(
        line.split("=", 1)
        for line in (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines()
        if line and not line.startswith("#") and "=" in line
    )
    version = props["mod_version"]
    mod_id = props["mod_id"]
    expected = ROOT / "build" / "libs" / f"{mod_id}-{version}.jar"
    require(expected.is_file(), f"Missing expected distributable: {expected.name}")
    with zipfile.ZipFile(expected) as jar:
        names = jar.namelist()
        entries = set(names)
        require(len(entries) == len(names), "Duplicate archive entries")
        require(jar.testzip() is None, "Invalid archive CRC")
        required = {
            "META-INF/neoforge.mods.toml",
            "META-INF/TEMPLATE_LICENSE.txt",
            f"{mod_id}.mixins.json",
            f"assets/{mod_id}/lang/en_us.json",
            "com/timelapsedeon/boreholes/Boreholes.class",
            "com/timelapsedeon/boreholes/worldgen/end/EndFeature.class",
            "com/timelapsedeon/boreholes/worldgen/nether/NetherFeature.class",
            "com/timelapsedeon/boreholes/worldgen/BoreholeCarver.class",
        }
        required.update(
            str(p.relative_to(ROOT / "src/main/resources")).replace("\\", "/")
            for p in (ROOT / "src/main/resources").rglob("*.json")
        )
        require(required <= entries, f"Missing resources: {sorted(required - entries)}")
        metadata = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode("utf-8"))
        mod = metadata["mods"][0]
        require(mod["modId"] == mod_id and mod["version"] == version, "Incorrect mod metadata")
        require("${" not in jar.read("META-INF/neoforge.mods.toml").decode("utf-8"), "Unexpanded metadata")
        require(set(d["modId"] for d in metadata["dependencies"][mod_id]) == {"minecraft", "neoforge"}, "Unexpected dependencies")
        forbidden = [
            n for n in names
            if n.endswith(("Test.class", ".java", ".py", ".log", ".bbmodel", ".jar", ".zip"))
            or any(part in {".git", ".gradle", ".cache", ".idea", "run", "audit", "crash-reports"} for part in n.split("/"))
            or n.startswith("data/minecraft/structure/end_city/")
        ]
        require(not forbidden, f"Unexpected development or copied assets: {forbidden}")
        for n in entries:
            if n.endswith(".json"):
                json.loads(jar.read(n))
        print(f"Verified {expected.name}: {len(entries)} entries; all three dimensions, metadata and resources present.")


if __name__ == "__main__":
    main()
