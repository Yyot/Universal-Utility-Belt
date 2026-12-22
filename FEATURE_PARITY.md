# Six-target feature parity

The six supported artifacts are built independently. Fabric 26.4.1 is the behavioral reference; the other five targets are still being brought up to that standard.

| Loader | Minecraft | Build + packaging | Runtime parity |
|---|---:|---|---|
| Fabric | 26.4.1 | Passing on latest branch CI | Existing Fabric reference; user-tested features noted separately |
| Fabric | 26.4 | Passing on latest branch CI | Not fully audited |
| Fabric | 26.3 | Passing on latest branch CI | Significant source parity work remains |
| NeoForge | 26.4.1 | Passing on latest branch CI | Native pouch-slot mixins are present; runtime application and behavior untested |
| NeoForge | 26.4 | Passing on latest branch CI | Native pouch-slot mixins are present; runtime application and behavior untested |
| NeoForge | 26.3 | Passing on latest branch CI | Legacy Slot API port compiles; runtime application and behavior untested |

## Implemented parity work on this branch

- NeoForge 26.4.1, 26.4, and 26.3 have server-side borrowed-tool tracking fixes, radial pouch swap payloads, and native InventoryMenu pouch-slot mixins.
- Fabric 26.3 has the local log exporter and expanded in-memory diagnostic log.
- NeoForge 26.4.1 has the local ZIP exporter and developer diagnostic screen.
- NeoForge 26.4.1/26.4/26.3 native pouch slots are real menu slots backed by the equipped belt inventory resolver. They are pouch-content slots only; no separate worn-belt equipment slot was introduced.
- All six targets currently compile and pass their packaging smoke tests at commit `06b26e9df6bd6756e27bc937ad15ca7f4fe0685f` (Actions run #1851).

## Remaining implementation gaps

1. Finish the Fabric 26.3 gameplay, inventory, radial, and diagnostics port. Its source tree is still materially smaller than the Fabric 26.4.1 reference.
2. Port the NeoForge 26.4.1 developer diagnostics, local ZIP exporter, live HUD/tracker behavior, and log controls to NeoForge 26.4 and 26.3.
3. Port and validate the generic cursor-on-belt deposit behavior consistently across all targets; the modern Fabric menu-click path is not interchangeable with older Fabric/NeoForge implementations.
4. Complete radial behavior parity, including server-confirmed deposit feedback, occupied-slot handling, merge/drop candidate rules, ninth-slot/buckle behavior, and close animation.
5. Audit settings, keybinds, updater behavior, recipes/tier rules, payload registration, tool interactions, and optional Punchy compatibility across every target.
6. Compare menu semantics for quick-move, pick-all, creative inventory, recipe-book layout transitions, and screen input guards.
7. Verify that the updater selects the newest successful Actions run across branches, requires the exact loader/version artifact, verifies SHA-256, stages a non-JAR extension, and restarts the active Modrinth profile correctly.
8. Run all six build/packaging checks after the remaining implementation, then perform loader/version-specific in-game validation. NeoForge runtime validation has not yet occurred.

## Updater behavior

The intended updater contract is to query completed successful GitHub Actions runs across branches, sort newest-first, and require the exact artifact name for the installed loader and Minecraft version. The downloaded archive must contain exactly one matching runtime JAR and a `SHA256SUMS` entry that verifies before staging.

The verified file is staged as `universalutilitybelt.update` in the active instance's `mods` directory. It deliberately has no `.jar` extension while Minecraft is running. The running JAR is never overwritten. On supported Modrinth profiles, the restart helper installs the staged file after Minecraft exits and relaunches the active instance; other launchers keep the verified file staged for manual installation.

These are source-level requirements, not proof that the Actions artifact download or launcher restart works in a live game.

## Validation rules

Compilation and packaging smoke tests establish that code compiles and required classes/resources are packaged. They do not prove runtime mixin application, inventory behavior, item lifecycle correctness, parity, or updater restart behavior. Do not declare feature parity until the source audit, all six CI jobs, and required in-game checks are complete.
