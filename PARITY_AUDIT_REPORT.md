# Technical Parity Audit — 2026-12-29

## Reference and targets

Fabric 26.4.1 is the authoritative implementation reference. The six targets are:

1. Fabric 26.4 (`src/`)
2. Fabric 26.4.1 (`fabric-26.4.1/`)
3. Fabric 26.3 (`fabric-26.3/`)
4. NeoForge 26.4.1
5. NeoForge 26.4
6. NeoForge 26.3

This report separates source/build evidence from gameplay verification. A successful build is not proof of runtime behavior.

## Audit evidence

- The complete recursive repository tree was compared across the six source/resource roots.
- Fabric 26.4 and Fabric 26.4.1 have identical Java source and resource files; the only differing file is loader metadata (`fabric.mod.json`).
- Fabric 26.3 contains the expected source and resource paths. Its code uses older 26.3 APIs, so the implementation is not byte-identical to 26.4.1.
- All three NeoForge targets contain the corresponding belt, borrowing, deposit, screen, debug, and visual-trace systems. Their source differences include version-specific GUI/event APIs.
- Recipe, item model, item-definition, and tag resource paths are present across the targets. No Worn or Specialist upgrade recipe is present.
- Latest CI run: [52591833853](https://github.com/Yyot/Universal-Utility-Belt/actions/runs/52591833853), head `4bf2b3dc`. All six build jobs and packaging checks passed. The release job was skipped as expected.

## Confirmed gaps found and corrected on develop

### NeoForge borrowed-tool returns

- A carried belt clicked onto a borrowed tool previously blocked the transfer without invoking the loan return manager.
- Added an identity-checked return path in all three NeoForge targets. A live loan can only return through its issuing belt; an orphan marker can be cleared before normal deposit.
- Cursor-held borrowed tools clicked onto a belt item now validate the clicked belt identity as well.

### NeoForge deposit validation

- Cursor-to-belt, radial, and native belt-item deposit paths could merge into an existing compatible stack without first applying the belt's current allow/deny rules.
- Added `canPlaceItem` validation before merging in all three NeoForge targets.
- Cursor-to-belt deposits now reject invalid/stale container menus using `stillValid`.
- Existing slot-capacity checks, partial merges, left/right click amounts, and exact clicked-belt targeting remain in place.

### G-key behavior

- NeoForge previously deposited an ordinary held item into the first empty pouch when G was pressed.
- Fabric 26.4.1 uses G to return a tracked borrowed tool; ordinary items use the radial/inventory deposit paths.
- NeoForge G-key handling now matches that behavior in all three targets.

### Pick Block

- NeoForge previously intercepted physical middle mouse regardless of the user's configured Pick Block binding.
- It now intercepts only the mouse button assigned to the actual Pick Block key mapping, matching the Fabric behavior.

### Diagnostics

- Added a local diagnostic ZIP exporter to all three NeoForge targets and wired it into the F8 debug screen.
- The archive includes available local Minecraft logs, recent crash reports, and UUB diagnostic entries. It does not upload or send the archive.
- NeoForge debug screens now expose Copy Logs, Clear Logs, Copy Server Log, Export ZIP, and Updater actions.

## Remaining technical review items

These are real remaining review items, not gameplay-test failures:

1. **Accessory-slot fallback difference:** Fabric belt right-click reports an equip failure when the accessory slot is unavailable. NeoForge currently opens the belt inventory when equipping fails. Confirm whether this is an intentional loader-specific fallback or should be aligned with Fabric.
2. **Debug-screen feature parity:** NeoForge has the key diagnostics, inventory/visual trackers, log-copy actions, and ZIP export, but its F8 screen is more compact than Fabric's screen (which also has richer inventory/tracking views, filtering, and pause controls). Exact UI parity is not yet established.
3. **Version-specific semantic review:** The 26.3 and NeoForge 26.4/26.3 source differences include API adaptations. The core paths listed above were inspected, but every changed method across all API-specific files has not yet received a line-by-line semantic sign-off.
4. **Updater:** The updater was not re-audited in this pass. Earlier checks covered artifact selection, success status, SHA-256, staging, and restart behavior; do not treat that earlier check as a fresh certification.
5. **Runtime behavior:** No in-game testing was performed. Runtime verification remains separate from the code audit.

## Current conclusion

The latest six-target build is green, and several concrete NeoForge parity defects were found and fixed. **Full functional parity is not yet certified.** The remaining code-review items above must be resolved before claiming the audit is complete; gameplay testing is a separate final verification step.
