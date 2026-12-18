#!/usr/bin/env python3
"""Fast packaging smoke tests for Universal Utility Belt loader JARs."""

from __future__ import annotations

import json
import sys
import tomllib
import zipfile
from pathlib import Path


def fail(message: str) -> None:
    raise SystemExit(f"SMOKE TEST FAILED: {message}")


def require(condition: bool, message: str) -> None:
    if not condition:
        fail(message)
    print(f"  PASS  {message}")


def read_json(archive: zipfile.ZipFile, entries: set[str], path: str) -> dict:
    require(path in entries, f"contains {path}")
    try:
        value = json.loads(archive.read(path))
    except (json.JSONDecodeError, UnicodeDecodeError) as exc:
        fail(f"{path} is not valid JSON: {exc}")
    require(isinstance(value, dict), f"{path} has a JSON object at its root")
    return value


def main() -> None:
    if len(sys.argv) != 3 or sys.argv[1] not in {"fabric", "neoforge"}:
        fail("usage: smoke_test_jar.py <fabric|neoforge> <build/libs directory>")

    loader, output_dir = sys.argv[1], Path(sys.argv[2])
    candidates = sorted(
        path for path in output_dir.glob("*.jar")
        if not path.name.endswith(("-sources.jar", "-javadoc.jar"))
    )
    require(len(candidates) == 1, f"exactly one runtime JAR found in {output_dir}")
    jar_path = candidates[0]
    print(f"Smoke-testing {loader} artifact: {jar_path}")

    try:
        archive = zipfile.ZipFile(jar_path)
    except (OSError, zipfile.BadZipFile) as exc:
        fail(f"cannot open runtime JAR: {exc}")

    with archive:
        entries_list = archive.namelist()
        entries = set(entries_list)
        require(len(entries_list) == len(entries), "JAR has no duplicate entry paths")
        bad_entry = archive.testzip()
        require(bad_entry is None, "all JAR entries pass CRC integrity checks")

        common_files = [
            "assets/universalutilitybelt/icon.png",
            "assets/universalutilitybelt/items/utility_belt.json",
            "assets/universalutilitybelt/models/item/utility_belt.json",
            "assets/universalutilitybelt/models/item/utility_belt_worn.json",
            "assets/universalutilitybelt/lang/en_us.json",
            "assets/universalutilitybelt/textures/gui/belt.png",
            "assets/universalutilitybelt/textures/gui/radial.png",
            "assets/universalutilitybelt/textures/item/utility_belt.png",
            "data/universalutilitybelt/recipe/utility_belt.json",
            "data/universalutilitybelt/tags/item/allowed.json",
            "data/universalutilitybelt/tags/item/denied.json",
        ]
        for path in common_files:
            require(path in entries, f"contains {path}")

        for path in common_files:
            if path.endswith(".json"):
                read_json(archive, entries, path)
            elif path.endswith(".png"):
                require(archive.read(path).startswith(b"\x89PNG\r\n\x1a\n"), f"{path} is a PNG")

        if loader == "fabric":
            metadata = read_json(archive, entries, "fabric.mod.json")
            require(metadata.get("schemaVersion") == 1, "Fabric metadata uses schema version 1")
            require(metadata.get("id") == "universalutilitybelt", "Fabric mod id is correct")
            require("\x24{" not in str(metadata.get("version", "")), "Fabric version placeholders are expanded")

            entrypoints = metadata.get("entrypoints", {})
            required_entrypoints = {
                "main": "com.universalutilitybelt.UniversalUtilityBelt",
                "client": "com.universalutilitybelt.client.UniversalUtilityBeltClient",
            }
            for key, class_name in required_entrypoints.items():
                declared = entrypoints.get(key, [])
                require(class_name in declared, f"Fabric {key} entrypoint is declared")
                class_path = class_name.replace(".", "/") + ".class"
                require(class_path in entries, f"Fabric {key} entrypoint class is packaged")

            mixin_path = "universalutilitybelt.mixins.json"
            mixins = read_json(archive, entries, mixin_path)
            mixin_package = mixins.get("package", "")
            for mixin_name in mixins.get("mixins", []) + mixins.get("client", []):
                class_path = f"{mixin_package.replace('.', '/')}/{mixin_name}.class"
                require(class_path in entries, f"Fabric mixin class {mixin_name} is packaged")

            require(
                "com/universalutilitybelt/client/screen/BeltScreen.class" in entries,
                "Fabric belt inventory screen class is packaged",
            )
            require(
                "com/universalutilitybelt/client/screen/RadialMenuScreen.class" in entries,
                "Fabric radial screen class is packaged",
            )
        else:
            metadata_path = "META-INF/neoforge.mods.toml"
            require(metadata_path in entries, "contains NeoForge mod metadata")
            try:
                metadata = tomllib.loads(archive.read(metadata_path).decode("utf-8"))
            except (tomllib.TOMLDecodeError, UnicodeDecodeError) as exc:
                fail(f"{metadata_path} is not valid TOML: {exc}")
            mods = metadata.get("mods", [])
            require(
                any(mod.get("modId") == "universalutilitybelt" for mod in mods),
                "NeoForge metadata declares universalutilitybelt",
            )
            neo_classes = [
                "com/universalutilitybelt/UniversalUtilityBeltNeoForge.class",
                "com/universalutilitybelt/NeoForgeContent.class",
                "com/universalutilitybelt/client/NeoForgeBeltScreen.class",
                "com/universalutilitybelt/client/NeoForgeBeltSettingsScreen.class",
                "com/universalutilitybelt/client/NeoForgeRadialScreen.class",
            ]
            for path in neo_classes:
                require(path in entries, f"packages {path}")

    print(f"SMOKE TEST PASSED: {jar_path.name}")


if __name__ == "__main__":
    main()
