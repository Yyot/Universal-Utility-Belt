# Technical Parity Audit — 2026-12-29

> **Note:** This report predates the combat settings and belt Mending changes. Its CI results and parity claims do not cover them.

## Scope

Fabric 26.4.1 is the reference implementation. The six supported targets are:

1. Fabric 26.4 (`src/`)
2. Fabric 26.4.1 (`fabric-26.4.1/`)
3. Fabric 26.3 (`fabric-26.3/`)
4. NeoForge 26.4.1
5. NeoForge 26.4
6. NeoForge 26.3

The audit distinguishes source/build verification from in-game behavior. A successful build is not runtime proof.

## Previously identified gaps — resolved

### Accessory equip, swap, and failure behavior

- NeoForge 26.4.1 and 26.4 now match Fabric's belt-slot behavior: equip into an empty dedicated slot, exchange one held belt with an already-equipped belt, never displace an unrelated accessory, and preserve the original equipped stack identity for outstanding borrowed-tool records.
- Reflective writes are verified and rolled back on failure.
- A missing or occupied accessory slot now reports the reason and returns an equip failure, rather than pretending to equip or opening the belt inventory as a different fallback.
- NeoForge 26.3 received the equivalent behavior through its direct Trinkets Updated API.

### Exact belt ownership and equipped-belt synchronization

- NeoForge 26.4's belt menu and right-click tool handler now construct owner-aware inventories for equipped belts, so changes are synchronized back through the accessory slot.
- NeoForge 26.3 now validates the exact belt stack that opened its menu, rather than re-running the "prefer a stocked belt" search on every click. The menu remains bound to that exact stack while it is equipped, carried, or in player inventory.
- NeoForge 26.4.1 already had these protections.

### Deposits and borrowed-tool behavior

- NeoForge cursor-to-belt, radial, and native belt-item deposits validate the current allow/deny rules before stack merging.
- Cursor deposits reject stale/invalid container menus and target the exact clicked belt.
- Borrowed tools clicked with their issuing belt return through the identity-checked loan path; a live loan cannot be deposited into a different belt.
- NeoForge G-key handling matches the reference: G returns a tracked borrowed tool. Shift+G now deposits the cursor stack across all six targets.
- The NeoForge Pick Block hook respects the user's configured Pick Block mouse binding.

### Debug screen parity

NeoForge 26.4.1, 26.4, and 26.3 now have the Fabric debug screen's main diagnostic controls and views:

- Event filters (all, errors, warnings, success, belt, inventory, radial)
- Pause/resume, copy filtered logs, clear logs, and copy server log
- Live inventory snapshot and inventory-change view (I)
- Slot/screen/borrow tracking view (T)
- Scrolling, keyboard filter cycling, and updater access
- Existing F7 visual tracing and F8 debug entry point remain available

The tracking view displays NeoForge's actual screen, slot, container, borrow, and return trace records rather than fabricating Fabric-only Trinkets overlay data.

### Updater audit and corrections

All six updater implementations were inspected.

- Search the GitHub Actions `build.yml` workflow across branches; accept only completed successful runs.
- Require the exact loader/Minecraft artifact name and an unexpired artifact.
- Extract the runtime JAR and SHA256SUMS, verify the manifest digest, and verify the staged bytes again before installation.
- API requests and artifact downloads have explicit timeouts.
- Stage as `universalutilitybelt.update` (not a `.jar`), and clean up the legacy `universalutilitybelt.update.jar`.
- Fabric now reports an installed-JAR-not-found state instead of offering an update it cannot safely install.
- Install/restart is disabled while a check or download is active and unless the staged digest still matches the currently selected artifact.
- The restart helper waits for Minecraft to exit, verifies the staged digest, replaces the identified installed JAR with rollback protection, and relaunches the active Modrinth profile.
- Removed the fixed default Modrinth installation path. Launcher discovery uses the running process path or Windows uninstall registry entries.

## Cross-version source review

- Fabric 26.4 and Fabric 26.4.1 have identical Java source and resources; only loader metadata differs.
- NeoForge 26.4.1 and 26.4 have the same feature behavior in the reviewed code paths. Remaining source differences are loader metadata, formatting/comments, payload-handler organization/order, and equivalent API-adapter code.
- Fabric 26.3 and NeoForge 26.3 have the same source/resource path counts as their 26.4.1 counterparts (no missing or extra paths). Their differences are version-specific API adaptations. The core NeoForge borrowed-tool lifecycle methods were compared directly and match.
- The 26.3 NeoForge menu owner-validation and direct Trinkets equip paths were specifically reviewed and corrected.

## Build verification

Latest code verification before this report refresh: [GitHub Actions run 52596442834](https://github.com/Yyot/Universal-Utility-Belt/actions/runs/52596442834). All six build jobs and packaging checks passed; release publication was skipped as expected.

## Current conclusion

**The previously identified technical gaps have been addressed, and all six targets build successfully. No known outstanding implementation gap remains from this audit.** In-game testing is still pending and is performed by the user; do not mark runtime behavior verified from CI alone.
