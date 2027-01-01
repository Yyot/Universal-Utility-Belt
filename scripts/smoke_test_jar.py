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

        # Validate every item definition and generated item-model texture
        # reference. This catches stale texture renames that a basic JAR
        # presence/CRC check would otherwise miss.
        item_model_prefix = "assets/universalutilitybelt/models/item/"
        for model_path in sorted(
            path for path in entries
            if path.startswith(item_model_prefix) and path.endswith(".json")
        ):
            model = read_json(archive, entries, model_path)
            textures = model.get("textures", {})
            if not isinstance(textures, dict):
                fail(f"{model_path} has an invalid textures object")
            for texture_name, texture_ref in textures.items():
                if not isinstance(texture_ref, str) or texture_ref.startswith("#"):
                    continue
                namespace, separator, texture_path = texture_ref.partition(":")
                if separator and namespace != "universalutilitybelt":
                    continue
                if not separator:
                    texture_path = texture_ref
                texture_asset = f"assets/universalutilitybelt/textures/{texture_path}.png"
                require(texture_asset in entries,
                        f"{model_path} texture {texture_name} -> {texture_ref} is packaged")

        item_definition_prefix = "assets/universalutilitybelt/items/"
        for item_path in sorted(
            path for path in entries
            if path.startswith(item_definition_prefix) and path.endswith(".json")
        ):
            item_definition = read_json(archive, entries, item_path)
            model_definition = item_definition.get("model", {})
            model_ref = model_definition.get("model") if isinstance(model_definition, dict) else None
            if not isinstance(model_ref, str):
                continue
            namespace, separator, model_path = model_ref.partition(":")
            if separator and namespace != "universalutilitybelt":
                continue
            if not separator:
                model_path = model_ref
            model_asset = f"assets/universalutilitybelt/models/{model_path}.json"
            require(model_asset in entries,
                    f"{item_path} model reference {model_ref} is packaged")

        if loader == "fabric":
            metadata = read_json(archive, entries, "fabric.mod.json")
            require(metadata.get("schemaVersion") == 1, "Fabric metadata uses schema version 1")
            require(metadata.get("id") == "universalutilitybelt", "Fabric mod id is correct")
            require(metadata.get("icon") == "assets/universalutilitybelt/icon.png",
                    "Fabric mod-list icon points to the packaged artwork")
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

            if "InventoryMenuBeltSlotsMixin" in mixins.get("mixins", []):
                require(
                    "com/universalutilitybelt/inventory/EquippedBeltSlot.class" in entries,
                    "Fabric equipped-belt rail slot implementation is packaged",
                )
            require(
                "com/universalutilitybelt/client/screen/BeltDebugScreen.class" in entries,
                "Fabric developer diagnostics screen is packaged",
            )
            require(
                "com/universalutilitybelt/client/BeltDebugLog.class" in entries,
                "Fabric developer diagnostics log is packaged",
            )

            # The modern Fabric cursor-to-belt click path uses a server-side
            # guard to cancel vanilla's competing menu transaction. Older
            # targets use different deposit/return paths and do not ship this
            # payload, so require the guard only when that interaction exists.
            if "com/universalutilitybelt/network/DepositOntoBeltPayload.class" in entries:
                guard_name = "BorrowedToolBeltClickGuardMixin"
                guard_path = f"{mixin_package.replace('.', '/')}/{guard_name}.class"
                require(guard_name in mixins.get("mixins", []),
                        "Fabric cursor-to-belt interaction registers the borrowed-tool click guard")
                require(guard_path in entries,
                        "Fabric borrowed-tool click guard class is packaged")

            require(
                "com/universalutilitybelt/client/screen/BeltScreen.class" in entries,
                "Fabric belt inventory screen class is packaged",
            )
            require(
                "com/universalutilitybelt/client/screen/RadialMenuScreen.class" in entries,
                "Fabric radial screen class is packaged",
            )
            require(
                "com/universalutilitybelt/network/DepositCursorItemPayload.class" in entries,
                "Fabric cursor-stack deposit payload is packaged",
            )
            require(
                "com/universalutilitybelt/network/RecoverCachedForPickPayload.class" in entries,
                "Fabric Pick Block recovery request is packaged",
            )
            require(
                "com/universalutilitybelt/network/RecoverCachedForPickResultPayload.class" in entries,
                "Fabric Pick Block recovery response is packaged",
            )
            require(
                "com/universalutilitybelt/mixin/MouseHandlerPickBlockMixin.class" in entries,
                "Fabric cache-safe middle-click mixin is packaged",
            )
            require(
                "MouseHandlerPickBlockMixin" in mixins.get("client", []),
                "Fabric Pick Block mixin is client-only",
            )
            require(
                "com/universalutilitybelt/client/BeltUpdater.class" in entries,
                "Fabric in-game updater is packaged",
            )
            require(
                "com/universalutilitybelt/client/screen/BeltUpdaterScreen.class" in entries,
                "Fabric updater screen is packaged",
            )
            updater_bytes = archive.read("com/universalutilitybelt/client/BeltUpdater.class")
            require(b"actions/workflows/build.yml/runs" in updater_bytes,
                    "Fabric updater searches GitHub Actions workflow runs across branches")
            require(b"actions/runs/" in updater_bytes and b"archive_download_url" in updater_bytes,
                    "Fabric updater downloads artifacts from the selected Actions run")
            require(b"conclusion" in updater_bytes and b"success" in updater_bytes,
                    "Fabric updater selects only successful completed builds")
            require(b"SHA256SUMS" in updater_bytes,
                    "Fabric updater verifies the Actions artifact SHA-256 manifest")
            require(b"api.github.com/repos/Yyot/Universal-Utility-Belt/releases" not in updater_bytes,
                    "Fabric updater no longer depends on published GitHub Releases")
            require(b"universalutilitybelt.update" in updater_bytes and b"universalutilitybelt.update.jar" not in updater_bytes,
                    "Fabric updater stages outside the loader-scanned .jar extension")
            require(b"java/time/Duration" in updater_bytes and b"connectTimeout" in updater_bytes and b"timeout" in updater_bytes,
                    "Fabric updater configures connection and per-request timeouts")
            require(b"TheCraft" not in updater_bytes and b"184cab6d-e997-4c7b-9f37-9bbbe1c80d7d" not in updater_bytes,
                    "Fabric updater contains no machine-specific Modrinth path or profile ID")
            restart_helper_path = "com/universalutilitybelt/client/ModrinthRestartHelper.class"
            require(restart_helper_path in entries, "Fabric active-instance Modrinth restart helper is packaged")
            restart_helper_bytes = archive.read(restart_helper_path)
            require(b"profiles" in restart_helper_bytes and b"--launch" in restart_helper_bytes,
                    "Fabric restart helper resolves and relaunches the active Modrinth profile")
            require(b"TheCraft" not in restart_helper_bytes and b"184cab6d-e997-4c7b-9f37-9bbbe1c80d7d" not in restart_helper_bytes,
                    "Fabric restart helper contains no machine-specific path or profile ID")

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
            require(
                any(mod.get("iconFile") == "assets/universalutilitybelt/icon.png" for mod in mods),
                "NeoForge mod-list icon points to the packaged artwork",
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
            neo_features = [
                "com/universalutilitybelt/NeoForgeDepositCursorItemPayload.class",
                "com/universalutilitybelt/NeoForgeRecoverCachedForPickPayload.class",
                "com/universalutilitybelt/NeoForgeRecoverCachedForPickResultPayload.class",
                "com/universalutilitybelt/client/NeoForgeBeltUpdater.class",
                "com/universalutilitybelt/client/NeoForgeBeltUpdaterScreen.class",
                "com/universalutilitybelt/client/NeoForgeClientEvents.class",
                "com/universalutilitybelt/client/NeoForgeClientNetwork.class",
                "com/universalutilitybelt/NeoForgeNetwork.class",
                "com/universalutilitybelt/NeoForgeBorrowedToolManager.class",
            ]
            for path in neo_features:
                require(path in entries, f"packages feature parity class {path}")

            neo_mixins_path = "universalutilitybelt.mixins.json"
            neo_mixins = read_json(archive, entries, neo_mixins_path)
            require(
                any(mixin.get("config") == neo_mixins_path for mixin in metadata.get("mixins", [])),
                "NeoForge metadata registers the inventory/creative mixin configuration",
            )
            for mixin_name in neo_mixins.get("mixins", []) + neo_mixins.get("client", []):
                class_path = f"com/universalutilitybelt/mixin/{mixin_name}.class"
                require(class_path in entries, f"NeoForge mixin class {mixin_name} is packaged")
            for path in [
                "com/universalutilitybelt/menu/NeoForgeEquippedBeltSlot.class",
                "com/universalutilitybelt/menu/NeoForgeBeltPouchMenuSlot.class",
                "com/universalutilitybelt/menu/NeoForgeBeltInventoryResolver.class",
                "com/universalutilitybelt/NeoForgeDepositResultPayload.class",
                "com/universalutilitybelt/NeoForgeBeltDebugLog.class",
                "com/universalutilitybelt/client/NeoForgeBeltDebugScreen.class",
            ]:
                require(path in entries, f"NeoForge inventory/diagnostics parity class {path} is packaged")
            updater_bytes = archive.read("com/universalutilitybelt/client/NeoForgeBeltUpdater.class")
            require(b"actions/workflows/build.yml/runs" in updater_bytes,
                    "NeoForge updater searches GitHub Actions workflow runs across branches")
            require(b"actions/runs/" in updater_bytes and b"archive_download_url" in updater_bytes,
                    "NeoForge updater downloads artifacts from the selected Actions run")
            require(b"conclusion" in updater_bytes and b"success" in updater_bytes,
                    "NeoForge updater selects only successful completed builds")
            require(b"SHA256SUMS" in updater_bytes,
                    "NeoForge updater verifies the Actions artifact SHA-256 manifest")
            require(b"api.github.com/repos/Yyot/Universal-Utility-Belt/releases" not in updater_bytes,
                    "NeoForge updater no longer depends on published GitHub Releases")
            require(b"universalutilitybelt.update" in updater_bytes and b"universalutilitybelt.update.jar" not in updater_bytes,
                    "NeoForge updater stages outside the loader-scanned .jar extension")
            require(b"java/time/Duration" in updater_bytes and b"connectTimeout" in updater_bytes and b"timeout" in updater_bytes,
                    "NeoForge updater configures connection and per-request timeouts")
            require(b"TheCraft" not in updater_bytes and b"184cab6d-e997-4c7b-9f37-9bbbe1c80d7d" not in updater_bytes,
                    "NeoForge updater contains no machine-specific Modrinth path or profile ID")
            restart_helper_path = "com/universalutilitybelt/client/ModrinthRestartHelper.class"
            require(restart_helper_path in entries, "NeoForge active-instance Modrinth restart helper is packaged")
            restart_helper_bytes = archive.read(restart_helper_path)
            require(b"profiles" in restart_helper_bytes and b"--launch" in restart_helper_bytes,
                    "NeoForge restart helper resolves and relaunches the active Modrinth profile")
            require(b"TheCraft" not in restart_helper_bytes and b"184cab6d-e997-4c7b-9f37-9bbbe1c80d7d" not in restart_helper_bytes,
                    "NeoForge restart helper contains no machine-specific path or profile ID")


    print(f"SMOKE TEST PASSED: {jar_path.name}")


if __name__ == "__main__":
    main()
