# Six-target feature parity

Fabric 26.4.1 remains the behavioral reference. The branch is still in progress; a green build is not a parity declaration.

| Loader | Minecraft | Latest branch build + packaging | Runtime parity |
|---|---:|---|---|
| Fabric | 26.4 | Passing | Not fully audited |
| Fabric | 26.4.1 | Passing | Reference target; previously tested Fabric behavior remains the known baseline |
| Fabric | 26.3 | Passing | Core borrowed-loan recovery improvements added; substantial feature port remains |
| NeoForge | 26.4.1 | Passing | Native pouch slots and diagnostics implemented; runtime untested |
| NeoForge | 26.4 | Passing | Native pouch slots and diagnostics implemented; runtime untested |
| NeoForge | 26.3 | Passing | Legacy Slot mixins, native pouch slots, and diagnostics implemented; runtime untested |

## Implemented on this branch

- NeoForge 26.4.1, 26.4, and 26.3: borrowed-tool identity/lifecycle fixes, radial pouch swap payloads, and native InventoryMenu pouch-content slots.
- NeoForge 26.4.1, 26.4, and 26.3: F8 developer diagnostic screen, in-memory log, Copy/Clear/Copy Server Log controls, and local ZIP export. The F8 key is registered on the older targets as well.
- Fabric 26.3: local log exporter, expanded diagnostic ring buffer, borrowed-loan recovery helpers, orphaned marker cleanup, and belt-upgrade loan association transfer.
- Fabric 26.4 and Fabric 26.4.1: current reference inventory, deposit, radial, and diagnostics implementation.
- NeoForge pouch slots are real vanilla menu slots backed by the belt inventory resolver. They are pouch-content slots only; no separate worn-belt equipment slot was introduced.
- Latest verified all-six build/packaging run: #1919, commit `e700c2e61c0de84a2d2d0cee7122215e6611478a`. All six target jobs passed.

## Remaining implementation gaps

1. Finish Fabric 26.3 gameplay, inventory, radial, and diagnostics parity. Its source tree remains materially smaller than the Fabric 26.4.1 reference.
2. Add the live debug HUD and full inventory/slot visual tracker parity to NeoForge targets; the F8 screen and local exporter are now present.
3. Port and validate generic cursor-on-belt deposit behavior consistently across all targets; modern Fabric menu-click handling is not interchangeable with older Fabric/NeoForge implementations.
4. Complete radial parity, including server-confirmed deposit feedback, occupied-slot handling, merge/drop candidate rules, ninth-slot/buckle behavior, and close animation.
5. Audit settings, keybinds, updater behavior, recipes/tier rules, payload registration, tool interactions, and optional Punchy compatibility across every target.
6. Compare menu semantics for quick-move, pick-all, creative inventory, recipe-book layout transitions, and screen input guards.
7. Verify updater Actions-artifact selection across branches, exact loader/version matching, SHA-256 verification, non-JAR staging, and active Modrinth profile restart.
8. After implementation and all-six CI pass, perform loader/version-specific in-game validation. NeoForge runtime validation has not yet occurred.

## Updater behavior

The intended updater contract is to query completed successful GitHub Actions runs across branches, sort newest-first, and require the exact artifact name for the installed loader and Minecraft version. The downloaded archive must contain exactly one matching runtime JAR and a `SHA256SUMS` entry that verifies before staging.

The verified file is staged as `universalutilitybelt.update` in the active instance's `mods` directory. It deliberately has no `.jar` extension while Minecraft is running. The running JAR is never overwritten. On supported Modrinth profiles, the restart helper installs the staged file after Minecraft exits and relaunches the active instance; other launchers keep the verified file staged for manual installation.

These are source-level requirements, not proof that the Actions artifact download or launcher restart works in a live game.

## Validation rules

Compilation and packaging smoke tests establish that code compiles and required classes/resources are packaged. They do not prove runtime mixin application, inventory behavior, item lifecycle correctness, parity, or updater restart behavior. Do not declare feature parity until the source audit, all six CI jobs, and required in-game checks are complete.
