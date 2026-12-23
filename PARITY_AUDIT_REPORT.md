# Universal Utility Belt — Six-Target Parity Audit

Audit snapshot: 2026-12-22 (repository timestamps)
Repository: Yyot/Universal-Utility-Belt
PR: #58, head branch `feature/full-six-target-26.4.1-parity`, base `review`
Reference snapshot SHA: `d2cdd0d865699dd080d9c60da796cb002eeb0063`
Working head SHA: `d2cdd0d865699dd080d9c60da796cb002eeb0063`
Reference source root: `fabric-26.4.1/`
This SHA identifies the complete repository snapshot used for this comparison; it is not a claim that the Fabric subdirectory has an independent Git commit.

## 1. Audit identity and scope

Targets: Fabric 26.4 (`src/`), Fabric 26.3 (`fabric-26.3/`), NeoForge 26.4.1, NeoForge 26.4, and NeoForge 26.3. Reference: Fabric 26.4.1.

The audit inspected the recursive tracked source/resource inventories for all six targets; the reference and target Java class inventories; key gameplay, client, networking, menu, diagnostics, updater, mixin, and metadata implementations; the build workflow; the parity/port-status documents; and the six packaged artifacts from Actions run #1945. It also checked the latest Actions run #1946 for the current head.

Evidence boundary: source-tree presence, selected method/control-flow inspection, resource path comparison, artifact inspection, and CI results are recorded separately. No Minecraft client/server was launched in this audit, so no gameplay or launcher behavior is marked runtime-verified. This report is an actionable gap report, not a claim that every method in every source file has received a complete line-by-line proof.

## 2. Executive summary

- All six build and packaging jobs passed on current head in Actions run #1946 (run ID 50944640108). The Chrome-friendly release job was skipped by its branch condition.
- The previous six-artifact forensic comparison is from successful run #1945 (commit 57532c430ef498153913dec5bd15443b1f4616a1).
- Feature parity is **not achieved**.
- Confirmed source-level parity gaps remain in Fabric 26.4, Fabric 26.3, and all three NeoForge targets.
- The borrowed Diamond Axe/chest restoration issue remains unverified and must remain open until reproduced and retested in-game.
- No in-game tests were performed during this audit.
- The 600–700 KB JAR gap is not reproduced by the six run #1945 artifacts; the measured compressed gap is approximately 88.5 KB at its largest. The exact external JAR pair that produced 600–700 KB is still needed if it differs from these artifacts.

## 3. Six-target parity matrix

Status key: PASS = equivalent implementation confirmed; PARTIAL = confirmed gaps or known differences; MISSING = required equivalent not found; BROKEN = known defect; RUNTIME TEST = code present but behavior unverified.

| Feature category | Fabric 26.4.1 reference | Fabric 26.4 | Fabric 26.3 | NeoForge 26.4.1 | NeoForge 26.4 | NeoForge 26.3 |
|---|---|---|---|---|---|---|
| Items, tiers, progression | RUNTIME TEST | PARTIAL | PARTIAL | PARTIAL | PARTIAL | PARTIAL |
| Inventory rail/menu slots | RUNTIME TEST | RUNTIME TEST | RUNTIME TEST | RUNTIME TEST | RUNTIME TEST | RUNTIME TEST |
| Radial interactions/deposits | RUNTIME TEST | PARTIAL | PARTIAL | RUNTIME TEST | RUNTIME TEST | RUNTIME TEST |
| Click-on-belt cursor deposit | Implemented in source | Implemented in source; server logic differs | MISSING as reference interaction path | MISSING as equivalent path | MISSING as equivalent path | MISSING as equivalent path |
| Borrow/return lifecycle | RUNTIME TEST | PARTIAL | PARTIAL | RUNTIME TEST | RUNTIME TEST | RUNTIME TEST |
| Chest/container restoration | BROKEN/UNRESOLVED report | BROKEN/UNRESOLVED report | RUNTIME TEST | RUNTIME TEST | RUNTIME TEST | RUNTIME TEST |
| Pick Block/cache recovery | RUNTIME TEST | RUNTIME TEST | RUNTIME TEST | RUNTIME TEST | RUNTIME TEST | RUNTIME TEST |
| Ground pickup routing | RUNTIME TEST | RUNTIME TEST | RUNTIME TEST | RUNTIME TEST | RUNTIME TEST | RUNTIME TEST |
| Settings/configuration | RUNTIME TEST | RUNTIME TEST | PARTIAL | PARTIAL | PARTIAL | PARTIAL |
| F8 diagnostics screen | Implemented in source | Implemented in source | Implemented in source | Implemented in source | Implemented in source | Implemented in source |
| Live debug HUD (S toggle) | Implemented in source | Implemented in source | Implemented in source | MISSING | MISSING | MISSING |
| Inventory/screen visual diagnostics | Implemented in source | Implemented in source | PARTIAL | MISSING | MISSING | MISSING |
| Updater and Modrinth restart | Implemented in source | Implemented in source | Implemented in source | Implemented in source | Implemented in source | Implemented in source |
| Build/package validation | PASS | PASS | PASS | PASS | PASS | PASS |

No category is marked fully PASS for gameplay parity. A successful build is not runtime verification.

## 4. Complete missing/incomplete feature checklist

### P0 — Borrowed-tool chest/container restoration

- Targets: all six; the concrete reported reproduction is from Fabric testing.
- Reference paths: `fabric-26.4.1/src/main/java/com/universalutilitybelt/UniversalUtilityBelt.java`, `client/InventoryDebugTracker.java`, and container/inventory click paths.
- Target evidence: user-provided reproduction/logs show a borrowed Diamond Axe moved from a belt pouch to a hotbar slot when opening a chest and not returning on close; a later open caused another hotbar slot to appear involved. A similar hoe test did not reproduce.
- Difference/consequence: a borrowed tool can remain in the hotbar after the container transition, risking incorrect state, duplication, or loss.
- Severity: Critical. Confidence: high that the reported symptom occurred; root cause and fix status are not established. Runtime test required.
- Required fix: reproduce with tracing enabled; capture menu open/close, selected slot, stack identity, loan ID, original belt UUID, pending-return record, and server/client snapshots; fix the exact lifecycle transition; test chest, double chest, other menus, repeated opens, hotbar changes, logout/rejoin, and full inventory.

### H1 — Fabric 26.4 root source is not behaviorally identical to Fabric 26.4.1

- Target: Fabric 26.4 (`src/`).
- Reference: `fabric-26.4.1/src/main/java/com/universalutilitybelt/UniversalUtilityBelt.java`; pending borrowed-return resolution and persistent identity-based return paths are present in the reference implementation.
- Target: `src/main/java/com/universalutilitybelt/UniversalUtilityBelt.java`; the file has 1,340 lines versus 1,436 in the reference and retains the older `swapWithBeltSlot` path where the reference contains pending-return lookup logic. The root client also registers an additional `RETURN_BORROWED_TOOL` middle-mouse key mapping absent from the reference.
- Additional difference: `src/main/java/com/universalutilitybelt/inventory/BeltDeposit.java` is 198 lines versus 230 in the reference and lacks the reference's expanded invalid-menu/slot/cursor rejection diagnostics and guards in the corresponding transaction path.
- Consequence: matching class and asset counts concealed a meaningful core borrowed-return implementation divergence.
- Severity: High. Confidence: high for source divergence; runtime impact needs testing.
- Required fix: port the reference's pending-return resolution, loan identity and validation behavior into the 26.4 root source while preserving intended 26.4-only UI/keybind differences only if explicitly required; compare every changed server transaction path; build and test.

### H2 — Fabric 26.3 missing the reference cursor-to-belt click interaction

- Target: Fabric 26.3.
- Reference files: `BeltItemDepositClient.java`, `BeltScreenInputGuard.java`, `inventory/BeltDeposit.java`, `inventory/BeltWithdraw.java`, `network/DepositOntoBeltPayload.java`, `network/StoreFromSlotPayload.java`.
- Target inventory: those reference paths are absent from `fabric-26.3/src/main/java`. Fabric 26.3 does contain older deposit payloads, radial logic, and a result payload; those are not proof of the same arbitrary-menu belt-item click behavior.
- Consequence: the reference workflow for depositing a cursor stack directly onto a belt item in inventory/container/equipment contexts is not demonstrated on 26.3.
- Severity: High. Confidence: high for missing paths; exact user-visible behavior needs runtime testing.
- Required fix: implement an older-API-compatible client click handler and server-authoritative transaction, or document a deliberate UX difference and demonstrate equivalent supported workflow. Include creative cursor safeguards and menu ID/slot validation.

### H3 — Fabric 26.3 missing visual screen tracing

- Target: Fabric 26.3.
- Reference files: `client/ScreenVisualDebugTracker.java`, `mixin/GuiGraphicsExtractorScreenTraceMixin.java`, `mixin/InventoryScreenVisualDebugMixin.java`, and F7 visual-debug registration in `UniversalUtilityBeltClient.java`.
- Target inventory: no equivalent screen visual tracker or its two render mixins; the 26.3 client key declarations do not include the reference F7 visual-debug key.
- Consequence: the reference's render-command diff and Trinkets hover-popup geometry diagnostics cannot be captured on this target.
- Severity: Medium. Confidence: high. Runtime test required after implementation.
- Required fix: port the tracker using 26.3 rendering APIs and register the matching hooks/keybinding; if the API cannot support identical draw-command capture, document the reduced diagnostic capability and preserve slot geometry/state tracing.

### H4 — NeoForge targets missing live diagnostics parity

- Targets: NeoForge 26.4.1, 26.4, and 26.3.
- Reference files: `client/BeltDebugHud.java`, `client/InventoryDebugTracker.java`, `client/ScreenVisualDebugTracker.java`, `mixin/GuiGraphicsExtractorScreenTraceMixin.java`, `mixin/InventoryScreenVisualDebugMixin.java`.
- Target evidence: NeoForge source inventories contain `NeoForgeBeltDebugScreen` and `NeoForgeBeltDebugLog`, but no equivalent live HUD, inventory snapshot tracker, or screen visual tracker. `NeoForgeClientEvents.java` registers B/G/R/H/V/K/F8; it does not register the reference S live-HUD toggle or F7 visual-debug key.
- Consequence: F8 log viewing exists, but the continuously rendered debug HUD, inventory/borrowed-location snapshots, and render-popup diagnostics are absent.
- Severity: Medium. Confidence: high. Runtime test required.
- Required fix: implement NeoForge-native HUD event rendering, a tick-driven inventory/borrowed-location tracker, and screen/slot visual diagnostics where API permits; wire settings and key mappings. Do not copy Fabric mixins blindly.

### H5 — NeoForge targets missing click-on-belt deposit equivalent

- Targets: all three NeoForge versions.
- Reference files: `client/BeltItemDepositClient.java`, `inventory/BeltDeposit.java`, `network/DepositOntoBeltPayload.java`.
- Target evidence: NeoForge has `NeoForgeDepositCursorItemPayload` and `NeoForgeNetwork.depositCursorItem`, which deposit cursor content into the currently resolved equipped belt; no equivalent `BeltItemDepositClient` path or payload carrying an open menu ID and clicked belt slot was found in the NeoForge source inventory. The existing `NeoForgeContainerScreenPouchClickMixin` concerns pouch menu clicks and is not proof of the arbitrary belt-item cursor workflow.
- Consequence: the Fabric reference workflow for clicking a carried item onto a belt item anywhere in an open menu is not demonstrated on NeoForge.
- Severity: High. Confidence: high for the missing equivalent path; runtime confirmation required.
- Required fix: implement a NeoForge screen input/event path and server-validated menu-slot transaction, including borrowed-tool return precedence, creative inventory handling, stale menu checks, stack merge rules, and accepted/rejected responses.

### H6 — NeoForge targets missing exportable diagnostic bundle and detailed trackers

- Targets: all three NeoForge versions.
- Reference files: `client/BeltLogExporter.java`, `client/InventoryDebugTracker.java`, `client/ScreenVisualDebugTracker.java`.
- Target evidence: NeoForge debug screen can copy its in-memory ring buffer and latest.log, but the equivalent ZIP diagnostic exporter and structured inventory/screen trackers are absent.
- Consequence: diagnostic evidence is less complete and harder to collect for parity bugs.
- Severity: Medium. Confidence: high.
- Required fix: add a portable diagnostic ZIP exporter without machine-specific paths, plus the structured trackers above.

### H7 — NeoForge 26.3 creative click guard uses a reduced backstop

- Target: NeoForge 26.3.
- Reference/other-target behavior: NeoForge 26.4 and 26.4.1 package both the menu-level and creative inventory screen click guards.
- Target evidence: NeoForge 26.3 has the menu-level creative belt-click mixin but no separate `NeoForgeCreativeModeInventoryScreenBeltClickMixin` in its source inventory.
- Consequence: the 26.3 implementation relies on a menu-level guard where newer targets also have screen-level protection. This is documented as an older GUI API adaptation, but equivalence is not established.
- Severity: Medium. Confidence: high for source difference; runtime test required.
- Required fix: verify all creative catalog/cursor/belt click paths on 26.3. Keep the reduced implementation only if tests demonstrate equivalent prevention of belt duplication or cursor desynchronization.

### H8 — resource-path parity is not complete by exact path

- Targets: Fabric 26.3 and all NeoForge versions.
- Reference resource paths absent by exact name: 15 tier item/model JSON paths, `textures/item/utility_belt_specialist_atlas.png`, and `trinkets/legacy_utility_belt.json` (17 paths total).
- NeoForge packages `utility_belt_netherite_atlas.png` instead of the reference's `utility_belt_specialist_atlas.png`, both measured at 13,500 bytes.
- Consequence: the atlas difference appears to be a naming substitution, but legacy compatibility and the other absent model/item paths have not yet been traced from item registration through runtime model resolution.
- Severity: Medium. Confidence: high for path absence; functional impact unverified.
- Required fix: map every absent path to item registrations, generated models, loader metadata, or a valid replacement. Restore only resources that are actually referenced/needed.

### H9 — Fabric 26.4.1 and Fabric 26.4 are not source-identical

- Targets: Fabric 26.4 versus Fabric 26.4.1.
- Evidence: selected source comparison shows significant divergence in `UniversalUtilityBelt.java` and `BeltDeposit.java`, even though their packaged JAR entry counts and resource totals match. The reference main class is 96 lines longer; deposit transaction source is 32 lines longer.
- Consequence: the 7,782-byte uncompressed artifact delta is not a reliable proxy for semantic parity.
- Severity: High. Confidence: high.
- Required fix: complete method-level parity comparison of core server lifecycle, loan state, return validation, menu click transactions, and client key/event registration. Port reference behavior to root Fabric 26.4.

### Items, settings, radial, networking, and updater — remaining verification

The six source trees contain platform-specific implementations for belt tiers, radial selection, pickup routing, cache recovery, settings, and updater functionality. Source inventory and smoke tests do not establish behavioral equivalence. These categories remain RUNTIME TEST or PARTIAL until the call paths, validation, edge cases, and live behavior are checked on each loader/version. In particular, NeoForge's map-backed server option state and payload dispatch need reconnect/disconnect and multiplayer verification; Fabric/NeoForge radial deposit result flows need accepted/rejected, stale slot, full stack, and partial stack tests.

## 5. Broken behavior and regression risks

1. Borrowed Diamond Axe remains in the hotbar after chest close in the reported Fabric test. Root cause not proven; do not mark fixed.
2. Belt/tool ownership can be lost or duplicated if a pending return, cursor transfer, selected hotbar change, or container menu transition is handled by two independent transactions. Reference click guard and identity-based return validation are specifically intended to prevent this.
3. Fabric 26.4 root still contains older return/deposit code compared with 26.4.1; this is a regression/parity risk even though the artifact sizes are nearly equal.
4. Missing cursor-to-belt menu interaction on Fabric 26.3 and NeoForge means those targets may have different UX and transaction behavior.
5. Missing diagnostic trackers on NeoForge makes subtle slot movement and borrowed-item lifecycle failures harder to diagnose.
6. Resource path differences may cause missing model/legacy compatibility behavior if not covered by alternate registrations.

## 6. JAR and resource comparison

Actual artifacts from successful Actions run #1945:

| Target | JAR bytes | Uncompressed entries | Entries | Class bytes / classes | Asset bytes / files | Uncompressed delta vs Fabric 26.4.1 |
|---|---:|---:|---:|---:|---:|---:|
| Fabric 26.4.1 | 1,902,253 | 2,289,885 | 199 | 515,322 / 89 | 1,767,979 / 64 | 0 |
| Fabric 26.4 | 1,898,875 | 2,282,103 | 199 | 507,544 / 89 | 1,767,979 / 64 | 7,782 |
| Fabric 26.3 | 1,836,301 | 2,085,028 | 164 | 397,777 / 70 | 1,681,225 / 48 | 204,857 |
| NeoForge 26.4.1 | 1,821,514 | 2,061,716 | 157 | 369,902 / 70 | 1,686,430 / 48 | 228,169 |
| NeoForge 26.4 | 1,818,514 | 2,056,017 | 154 | 364,179 / 67 | 1,686,459 / 48 | 233,868 |
| NeoForge 26.3 | 1,813,754 | 2,046,560 | 151 | 354,313 / 65 | 1,686,929 / 48 | 243,325 |

The 600–700 KB discrepancy is not reproduced by these six artifacts. The maximum compressed JAR difference is 88,499 bytes (Fabric 26.4.1 versus NeoForge 26.3); the largest uncompressed delta is 243,325 bytes. The exact files behind the larger reported gap are not available in this comparison.

Tracked source totals at the audit snapshot:

| Source set | Files | Tracked bytes |
|---|---:|---:|
| Fabric 26.4.1 | 147 | 2,200,696 |
| Fabric 26.4 | 143 | 2,188,997 |
| Fabric 26.3 | 117 | 1,994,733 |
| NeoForge 26.4.1 | 118 | 1,938,113 |
| NeoForge 26.4 | 117 | 1,939,441 |
| NeoForge 26.3 | 115 | 1,933,993 |

No duplicate-entry finding was recorded in the previous artifact scan. Exact-path omissions are listed in H8; their functional significance is not established by filename comparison alone.

## 7. Runtime test checklist

Not run in this audit. These must be performed in a live client/server environment for each supported target:

1. Equip each tier; verify capacities, locked slots, unstackability, upgrades only when empty, and legacy item migration.
2. Test belt rail click, right-click, drag, shift-click, quick-move, cursor carry, belt swap, multiple belts, creative inventory, and recipe-book open/closed layout.
3. Test radial hold/release, selection, left-click permanent swap, right-click borrow, deposits, center hub, partial stack merge, full pouch, stale state, and rejected server transaction.
4. Borrow each tool type; move the belt, move the tool, change hotbar selection, swap belts, use full inventory, disconnect/reconnect, die, reload world, and recover orphaned markers.
5. Reproduce the borrowed Diamond Axe chest bug: borrow from a known pouch; open a chest; record tool location and loan ID; close chest; change selected hotbar slot; reopen/close; compare server/client snapshots and total item counts. Expected: exactly one tool instance and return to the original belt/pouch when Auto Return applies; otherwise a single tracked pending loan with no duplicate.
6. Repeat container test with double chest, barrel, shulker, crafting table, and other menus.
7. Test Pick Block with cached borrowed tool, empty/full hotbar, repeated middle-click, and missing cache.
8. Test ground pickup routing for matching cached stacks, partial stack, full inventory, and dropped remainder.
9. Verify every setting's default, save/reload persistence, keybind remapping, and client/server synchronization.
10. Verify F8, S HUD, F7 visual tracing, copy logs, copy server log, and ZIP export where implemented.
11. Test updater discovery across branches, newest successful matching artifact, pagination, expiry, checksum mismatch, malformed/multiple JAR archive, timeout, and failure recovery.
12. Verify Modrinth relaunch using the actual active profile and instance; confirm no hardcoded profile path and no staged .jar duplicate.
13. Test multiplayer: two players with separate belts/loans; ensure packets cannot target another player's inventory, stale container IDs are rejected, and disconnect cleanup is safe.

## 8. Prioritized implementation plan

### Critical
- P0-01: Reproduce and fix borrowed Diamond Axe/chest restoration lifecycle; test all container transitions and item-count invariants.
- P0-02: Add transaction-level regression tests for no duplicate/lost borrowed stacks on pending/active return, cursor transfer, belt swap, and full inventory.

### High
- H-01: Bring Fabric 26.4 root server loan/return/deposit logic to reference semantics.
- H-02: Port server-authoritative cursor-to-belt click deposit to Fabric 26.3.
- H-03: Implement equivalent click-on-belt deposit on all NeoForge targets.
- H-04: Complete semantic audit of all NeoForge borrow/return and payload validation paths against the Fabric reference.
- H-05: Map the 17 absent resource paths to registrations/references; restore or justify each.

### Medium
- M-01: Add Fabric 26.3 visual screen tracing and F7 diagnostic toggle.
- M-02: Add NeoForge live debug HUD and S toggle.
- M-03: Add NeoForge inventory/borrowed-location snapshot tracker.
- M-04: Add NeoForge screen/slot visual tracing or document API-based equivalent.
- M-05: Add NeoForge ZIP log exporter.
- M-06: Prove NeoForge 26.3 creative click protection equivalent to 26.4/26.4.1.
- M-07: Complete semantic comparisons for settings, radial acceptance/rejection, pickup routing, Pick Block ordering, and updater error paths.

### Low
- L-01: Normalize parity documentation to distinguish source, package, and runtime verification.
- L-02: Record per-target test evidence and exact artifact SHA-256 values for future regression comparisons.

## 9. Final parity verdict

- **Fabric 26.4:** Not at parity. Core borrowed-return and deposit transaction code diverges from the reference despite matching package entry counts and resource totals. Ready for limited targeted testing, not a parity sign-off.
- **Fabric 26.3:** Not at parity. Cursor-to-belt click path and visual diagnostics are missing; additional 26.3 API differences and core lifecycle semantics require comparison. Build/package passes; runtime not verified.
- **NeoForge 26.4.1:** Not at parity. Core platform implementations exist and build/package passes, but click-on-belt deposit, live HUD, inventory/screen visual trackers, and log export are missing or not equivalent. Runtime not verified.
- **NeoForge 26.4:** Same major gaps as 26.4.1; additionally needs independent semantic comparison of its slightly different client event and borrow-manager implementation. Runtime not verified.
- **NeoForge 26.3:** Same major gaps plus the reduced creative click-guard implementation requires runtime proof. Runtime not verified.
- **Fabric 26.4.1 reference:** Build/package passes. Its own borrowed Diamond Axe/chest behavior remains a reported unresolved runtime defect; the reference should not be treated as bug-free merely because it is the baseline.

## Validation record

- Current PR head: `d2cdd0d865699dd080d9c60da796cb002eeb0063`.
- Current Actions run #1946 (run ID 50944640108): six build and packaging jobs succeeded. The publish-release job was skipped by its branch condition.
- Previous artifact inspection: run #1945, all six runtime JARs opened and measured.
- No live Minecraft test or Modrinth restart test was performed by this audit.
- PR #58 remains open and unmerged; no branch move or merge was performed.


---

## 10. Fabric-only parity refresh — 2026-12-22

This addendum supersedes stale Fabric findings above where they conflict. It was checked against branch `work/fabric-three-version-parity`, based on `feature/full-six-target-26.4.1-parity`. This is a source inspection only; no build or in-game test was run as part of this refresh.

### Corrected facts

- Fabric 26.4 root `src/main/java/com/universalutilitybelt/UniversalUtilityBelt.java` and Fabric 26.4.1 `fabric-26.4.1/src/main/java/com/universalutilitybelt/UniversalUtilityBelt.java` are byte-for-byte the same Git blob: `86930d8916bac93a04794e17f8e1d0360a9afb01` (83,609 bytes). Earlier H1/H9 statements that these files differ are stale and incorrect for this branch head.
- Fabric 26.3 already contains `BeltItemDepositClient.java`, `ScreenVisualDebugTracker.java`, `GuiGraphicsExtractorScreenTraceMixin.java`, `InventoryScreenVisualDebugMixin.java`, F7 visual tracing, and F8 debug-screen registration. Earlier H2/H3 claims that those complete features are absent are stale and incorrect.
- The 26.3 screen tracing implementation is an API-adapted variant: its InventoryScreen mixin passes mouse coordinates to `ScreenVisualDebugTracker.render`, while 26.4.1 uses the newer render signature. Its extractor mixin records fill and item submissions; 26.4.1 additionally records sprite/blit submissions. This is a confirmed diagnostic fidelity difference, not a complete absence.
- Both Fabric 26.3 and 26.4.1 have the arbitrary-menu belt click handler and creative-inventory protection in `BeltItemDepositClient`. 26.3 uses integer mouse button checks (0/1), whereas 26.4.1 uses `event.isLeftMouse()/isRightMouse()`. Their click transaction branches are substantially similar. Therefore H2 is withdrawn.
- Fabric 26.3 already has F7/F8/S key mappings and `BeltDebugHud.register()`; therefore H3's claim that the F7 visual key and visual tracker are missing is withdrawn.

### Confirmed Fabric 26.3 deltas still requiring port/review

1. **Core loan/return lifecycle is behind the 26.4.1 reference.** The 26.4.1 main class includes public `hasActiveBorrowedLoan`, diagnostic location methods `describeBeltIdentityLocations` and `describeTrackedStackLocations`, expanded return overload `tryReturnBorrowedTool(..., String returnPath)`, pending-return/identity-aware behavior, and other methods absent or less complete in the 26.3 main class. The 26.3 source has 1,288 lines versus 1,436 in 26.4.1. This is a confirmed source parity gap, but APIs and control flow must be ported selectively rather than replacing the 26.3 file wholesale.
2. **Client tool-selection behavior differs.** 26.4.1 has `onHotbarFocusChanged` and calls it when the selected hotbar slot changes, preventing the mining selector from immediately borrowing the same tool again while attack remains held. This method/call is absent in 26.3. Porting requires checking the 26.3 target-selection/tick semantics.
3. **26.4.1 has a creative cursor guard before opening the server-backed belt menu.** It blocks belt opening if the creative catalog cursor holds an item. The 26.3 client instead has an older additional inventory-screen belt access button, a dedicated updater key, and a middle-mouse return mapping. Those are existing 26.3 behaviors and must not be deleted merely to match 26.4.1.
4. **Client classes differ in size and behavior.** `UniversalUtilityBeltClient.java` is 53,347 bytes on 26.3 and 52,343 bytes on 26.4.1. The 26.3 class has `RETURN_BORROWED_TOOL` and `OPEN_UPDATER`; the 26.4.1 class has `DEBUG_WINDOW`, creative cursor safeguards, and the hotbar-focus fix. The exact intended retention/removal of 26.3-only controls needs to be deliberate.
5. **Visual trace event coverage differs.** 26.3's `GuiGraphicsExtractorScreenTraceMixin` records fills and items. 26.4.1 also records sprite and blit events. The 26.3 `ScreenVisualDebugTracker` uses a mouse-coordinate render signature and has slightly fewer bytes. Add sprite/blit hooks only if those methods exist with compatible signatures on 26.3; keep the working 26.3 hooks intact.

### Fabric 26.3 click-handler verification

- Both targets register `BeltItemDepositClient.register()`.
- Both intercept left/right click events on arbitrary `AbstractContainerScreen` slots, resolve the menu slot index, preserve native handling for cursor-held belts, route borrowed-tool-on-belt to a server return request, send `DepositOntoBeltPayload` for normal cursor-stack deposit, and block invalid cursor-on-belt swaps.
- The 26.3 implementation also uses the older screen callback signatures and includes an `InventoryScreen` import; this is an API-level difference, not proof of missing behavior.
- Remaining work is transaction-path equivalence testing: server payload validation, stale menu IDs, slot ownership, partial/full stack acceptance, creative mode, and return precedence.

### Current implementation status on this branch

- Dedicated branch `work/fabric-three-version-parity` exists.
- No source code has yet been changed on this branch; the work so far is source inspection and this correction to the audit record.
- Do not mark Fabric parity complete based on these findings. The highest-priority implementation gap is the 26.3 core loan/return lifecycle and client hotbar-focus behavior, followed by diagnostics fidelity and a full comparison of inventory/radial/settings/updater behavior.
- The reported borrowed Diamond Axe/chest-close failure remains unresolved and is not proven fixed by any source comparison. It requires an actual runtime reproduction and regression test.
- No code was copied wholesale from 26.4.1 into 26.3. The 26.3 API surface differs, and blind replacement risks a non-compiling target or behavioral regressions.

### Revised Fabric completion gate

1. Port the reference loan identity, pending-return validation, and return-path diagnostics into 26.3 with its native API adaptations.
2. Port the 26.4.1 hotbar-focus-change behavior into 26.3 without breaking its updater, belt access, or middle-mouse controls unless a deliberate UX decision says otherwise.
3. Compare and reconcile click-on-belt, radial deposits, pickup routing, Pick Block ordering, config sync, and updater behavior across all three Fabric versions.
4. Increase 26.3 visual trace coverage only where the 26.3 GUI API supports it; keep F7/F8/S features that already exist.
5. Run the three-target Fabric build/package matrix and inspect all artifacts.
6. Run the live gameplay checklist in section 7 on each target, with special attention to the borrowed Diamond Axe/container lifecycle.
7. Refresh this report from the resulting commit and attach exact Actions run/job results. Only then call Fabric parity complete and proceed to NeoForge.
