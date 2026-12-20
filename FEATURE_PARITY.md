# Six-target feature parity

The six supported artifacts are built independently:

| Loader | Minecraft | Cursor-stack deposit | Cache-safe middle-click Pick Block | In-game updater |
|---|---:|---|---|---|
| Fabric | 26.3 | Shift+G (G alone deposits the held item) | Yes | F9 |
| Fabric | 26.4 | Inventory belt button | Yes | Developer debug screen |
| Fabric | 26.4.1 | Inventory belt button | Yes | Developer debug screen |
| NeoForge | 26.3 | Shift+G (G alone deposits the held item) | Yes | F9 |
| NeoForge | 26.4 | Inventory belt button | Yes | F9 |
| NeoForge | 26.4.1 | Inventory belt button | Yes | Developer debug screen |

## Updater behavior

The updater checks the matching review-channel release and verifies the downloaded JAR against its published SHA-256 digest. It stages the verified file as `universalutilitybelt.update.jar` in the active instance's `mods` directory.

The **Open Mods Folder** action is deliberately launcher-neutral. It does not assume a particular Modrinth installation, profile ID, or Windows username. Close Minecraft, replace the existing Universal Utility Belt JAR with the staged JAR, and relaunch the instance. The running JAR is never overwritten.

## Validation

The packaging smoke test checks that each built JAR contains the cursor-deposit payload, Pick Block recovery payloads, loader-specific updater and updater screen, and the middle-click recovery implementation. Fabric builds additionally verify that the Pick Block mixin is registered as client-only. Updater bytecode is checked for the expected review-channel tag filter and for absence of the previous machine-specific Modrinth path/profile ID.

These are packaging and compilation checks. They do not replace in-game runtime testing on each loader/version combination.
