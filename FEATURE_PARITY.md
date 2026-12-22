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

## Borrowed-tool click protection

The server-side `BorrowedToolBeltClickGuardMixin` is intentionally present in the
Fabric 26.4 and 26.4.1 artifacts (the root and `fabric-26.4.1` source sets).
Those targets include the `DepositOntoBeltPayload` cursor-to-belt interaction:
when a tracked borrowed tool is carried over any belt slot, the guard cancels
vanilla's independent menu-click transaction. This includes the issuing belt.
The custom return request remains responsible for a successful return to the
issuing belt; vanilla must not perform a second, independent deposit.

This mixin is not copied into Fabric 26.3 or the NeoForge targets. Those targets
use different deposit/return implementations rather than the modern Fabric
cursor-to-belt menu interaction. NeoForge routes borrowed-tool returns through
`NeoForgeBorrowedToolManager`, which validates the loan record before restoring
the original belt slot and displaced hotbar stack. Applying the Fabric mixin
to those targets without an equivalent menu-click path would be incorrect.

The Fabric packaging smoke test requires the guard to be both registered and
packaged whenever `DepositOntoBeltPayload` is present. NeoForge smoke tests
also require its borrowed-tool manager class to be packaged. These checks
verify packaging/configuration, not runtime click behavior.

## Updater behavior

All six updater implementations query the GitHub Actions `build.yml` workflow, not GitHub Releases. They search completed runs across all branches, keep only runs with `conclusion=success`, and select the newest run containing the exact, unexpired artifact for the installed loader and Minecraft version. Successful runs for other targets, runs without the requested artifact, and expired artifacts are skipped while searching older runs.

The downloaded Actions artifact must contain exactly one runtime JAR and a `SHA256SUMS` manifest. The updater verifies the JAR digest before staging it as `universalutilitybelt.update` in the active instance's `mods` directory. The staged file deliberately has no `.jar` extension, so it cannot be discovered as a duplicate mod while Minecraft is running. The running JAR is never overwritten.

The updater uses a 10-second connection timeout and a 30-second timeout for each HTTP request. It does not depend on release tags, a specific branch, a hardcoded profile ID, or a machine-specific installation path.

## Validation

The packaging smoke tests check that each built JAR contains the cursor-deposit payload, Pick Block recovery payloads, loader-specific updater and updater screen, and middle-click recovery implementation. Fabric builds additionally verify that the Pick Block mixin is registered as client-only. Updater bytecode is checked for the Actions artifact lookup and for absence of the previous machine-specific Modrinth path/profile ID.

These are compilation and packaging checks. They do not replace in-game runtime testing on each loader/version combination, and they do not establish full feature parity by themselves.


## Inventory rail, radial actions, and diagnostics

The equipped-belt pouch rail is implemented as real menu slots, not a visual-only decoration. Fabric 26.3 and all three NeoForge targets append live pouch slots to the player's inventory menu, resolve the current equipped/carried belt, enforce tier capacity and item restrictions, and position the rail alongside the recipe book. The NeoForge targets also register the creative inventory/menu click guards so a belt cannot be duplicated or moved through creative slot transactions.

The radial selector uses the same action model across the targets:
- Left-click an eligible empty pouch to deposit the selected hotbar stack.
- Left-click an occupied outer pouch to permanently swap it with the selected hotbar slot.
- Right-click an occupied outer pouch to borrow it through the tracked-loan system.
- The center buckle is a deposit target only after all eight outer pouches are full.
- A deposit request is validated by the server. The radial selector waits for its acknowledgment and only closes after a successful deposit; rejected deposits leave the wheel open.

F8 opens the non-pausing developer diagnostics screen on all six targets. The screen reports belt state and recent events, supports copying the in-memory diagnostics and latest server log, and links to the updater. NeoForge diagnostics retain borrow/return events and server-confirmed radial deposit outcomes. Fabric 26.3 now has its own diagnostics ring buffer and radial interaction events.

## Validation boundary

The packaging smoke test now verifies the inventory-rail mixin registrations and classes, NeoForge mixin configuration, diagnostics screens/logs, and server deposit-result payloads in the produced JARs. A passing packaging test proves those classes/resources are present; it does not prove the mixins apply correctly at runtime or that GUI interactions behave correctly in-game.

All six targets still require live testing for rail click/drag and quick-move behavior, recipe-book layout, creative inventory protection, radial deposit acceptance/rejection, permanent swaps, borrowed-tool restoration, and the updater's Modrinth restart path.


## Follow-up parity implementation: live diagnostics

A follow-up comparison found that the compact live diagnostic HUD was not wired to a key even in the 26.4.1 Fabric client. The S key is now registered and consumes a key press to toggle that overlay on the Fabric 26.4 and 26.4.1 reference modules. Fabric 26.3 now has the same HUD class, S key binding, translation, and client registration.

Fabric 26.3 also now runs the shared inventory/borrowed-item snapshot tracker each client tick. It records player inventory, cursor, belt pouch contents, menu slot changes, and borrowed-item locations into the diagnostics model.

This follow-up is intentionally not described as six-target completion: the equivalent live HUD toggle and full inventory/borrowed-item snapshot tracker are still outstanding on NeoForge. The visual inventory popup tracker and belt-item cursor-click deposit workflow also remain subject to a separate loader-by-loader implementation and runtime audit.


## End-to-end parity audit — 2026-12-22

Fabric 26.4.1 remains the behavioral reference. This audit distinguishes source-file presence from equivalent behavior: NeoForge intentionally uses platform-specific classes and payloads, so class-name comparison alone is not a parity test.

### Confirmed source-level gaps from the reference inventory

| Target | Findings relative to Fabric 26.4.1 | Status |
|---|---|---|
| Fabric 26.4 (src) | Missing the reference diagnostic log exporter source. The rest of the reference Java path inventory is present; behavior still requires method/config/registration comparison. | Open |
| Fabric 26.3 | Missing the reference cursor-to-belt interaction client, screen visual tracker and its render mixins, belt deposit/withdraw helper classes, screen input guard, and several corresponding payload/mixin classes. Some older-target equivalents exist under different names and must be behaviorally checked before treating them as absent. | Open |
| NeoForge 26.4.1 | Platform-specific implementation, not a path-for-path port. Existing custom debug log/screen, client events, client config, radial screen, inventory menu and payload implementations require a feature-by-feature comparison with the reference. | Open |
| NeoForge 26.4 | Same platform-specific comparison required; debug HUD and live inventory/screen tracing are not yet demonstrated equivalent. | Open |
| NeoForge 26.3 | Same platform-specific comparison required; debug HUD and live inventory/screen tracing are not yet demonstrated equivalent. | Open |

### Implementation in this audit pass

- Added the optional AccessoryCompat bridge to Fabric 26.3 so the inventory diagnostic tracker can resolve the equipped belt without a hard dependency on the optional accessory API.
- Adjusted Fabric 26.3 live HUD registration to the older Fabric HUD callback signature.
- The first CI run exposed these Fabric 26.3 compile errors; they are being corrected before treating that target as build-validated.

### Validation boundary

A successful build and packaging smoke test proves compilation and packaging checks only. It does not prove in-game behavior. In particular, cursor-click deposits, visual popup tracing, live HUD parity, inventory tracking, menu slot behavior, borrowed-tool restoration, and launcher restart behavior need target-specific runtime verification. No target is declared fully feature-parity complete by this audit entry.


## Packaged-artifact forensic comparison — Actions run #1945

Artifacts were downloaded from the successful six-target Actions run for commit `57532c430ef498153913dec5bd15443b1f4616a1` and the JARs were inspected directly (not inferred from source-tree counts). The table reports the actual runtime JAR byte length and the sum of uncompressed ZIP entry sizes inside each JAR. The six build jobs in run #1945 all completed successfully; this is compile/package validation only.

| Target | JAR bytes | Uncompressed entries | Entries | Class bytes / classes | Asset bytes / files | Delta uncompressed vs Fabric 26.4.1 |
|---|---:|---:|---:|---:|---:|---:|
| Fabric 26.4.1 (reference) | 1,902,253 | 2,289,885 | 199 | 515,322 / 89 | 1,767,979 / 64 | 0 |
| Fabric 26.4 | 1,898,875 | 2,282,103 | 199 | 507,544 / 89 | 1,767,979 / 64 | 7,782 |
| Fabric 26.3 | 1,836,301 | 2,085,028 | 164 | 397,777 / 70 | 1,681,225 / 48 | 204,857 |
| NeoForge 26.4.1 | 1,821,514 | 2,061,716 | 157 | 369,902 / 70 | 1,686,430 / 48 | 228,169 |
| NeoForge 26.4 | 1,818,514 | 2,056,017 | 154 | 364,179 / 67 | 1,686,459 / 48 | 233,868 |
| NeoForge 26.3 | 1,813,754 | 2,046,560 | 151 | 354,313 / 65 | 1,686,929 / 48 | 243,325 |

**Important correction to the reported 600–700 KB gap:** the current successful run's actual reference JAR is about 1.90 MB compressed. Its largest uncompressed delta among these targets is 243,325 bytes (NeoForge 26.3), not 600–700 KB. The compressed JAR size delta is about 88.5 KB for NeoForge 26.3. Therefore the claimed 600–700 KB is not reproduced by the artifacts from this run. If that figure came from a different pair of JARs or a different measurement (for example, filesystem folder size, stale artifacts, or source checkout size), those exact files are needed to explain that separate comparison. This finding does not prove functional parity.

### Where the measured deltas come from

- Fabric 26.4 has the exact same 199 entry paths and same resource totals as Fabric 26.4.1. Its uncompressed difference is 7,782 bytes, entirely within class/metadata byte-size differences; this is a strong packaging-level match, not a behavioral proof.
- Fabric 26.3 is 204,857 bytes smaller uncompressed: 117,545 fewer class bytes and 86,754 fewer asset bytes, plus small metadata/data differences. It packages 36 fewer paths than the reference (19 class paths and 17 resource paths) and one legacy atlas resource under a different name.
- NeoForge 26.4.1 is 228,169 bytes smaller uncompressed: 145,420 fewer class bytes, while its assets are only 81,549 bytes lower. It has 70 classes versus 89 in Fabric reference, but many NeoForge classes are platform-specific replacements and must be mapped by behavior rather than filename. It has 17 fewer resource paths and one differently named atlas texture.
- NeoForge 26.4 is 233,868 bytes smaller uncompressed; NeoForge 26.3 is 243,325 bytes smaller. These include both fewer class bytes and the same 17 missing/differently named resource paths relative to Fabric 26.4.1.

The 17 reference resource paths absent by exact name from NeoForge (also absent from Fabric 26.3) are:

- `assets/universalutilitybelt/items/utility_belt_advanced_iron.json`
- `assets/universalutilitybelt/items/utility_belt_expert_gold.json`
- `assets/universalutilitybelt/items/utility_belt_masterwork_diamond.json`
- `assets/universalutilitybelt/items/utility_belt_netherite.json`
- `assets/universalutilitybelt/items/utility_belt_reinforced_copper.json`
- `assets/universalutilitybelt/models/item/utility_belt_advanced_iron.json`
- `assets/universalutilitybelt/models/item/utility_belt_advanced_worn.json`
- `assets/universalutilitybelt/models/item/utility_belt_expert_gold.json`
- `assets/universalutilitybelt/models/item/utility_belt_expert_worn.json`
- `assets/universalutilitybelt/models/item/utility_belt_masterwork_diamond.json`
- `assets/universalutilitybelt/models/item/utility_belt_masterwork_worn.json`
- `assets/universalutilitybelt/models/item/utility_belt_netherite.json`
- `assets/universalutilitybelt/models/item/utility_belt_reinforced_copper.json`
- `assets/universalutilitybelt/models/item/utility_belt_reinforced_worn.json`
- `assets/universalutilitybelt/models/item/utility_belt_specialist_worn.json`
- `assets/universalutilitybelt/textures/item/utility_belt_specialist_atlas.png`
- `assets/universalutilitybelt/trinkets/legacy_utility_belt.json`

NeoForge instead packages `utility_belt_netherite_atlas.png` (13,500 bytes) where the reference uses `utility_belt_specialist_atlas.png` (13,500 bytes). That appears to be a naming/asset mapping difference, not a size loss. The 16 other exact-path omissions require checking item registrations, model references, and legacy compatibility before porting; copying unused legacy models would inflate JARs without adding functionality.

### Source checkout measurements

At the same commit, the recursive Git tree contained these tracked source/resource byte totals (all tracked files beneath each target root, not compiled class sizes):

| Source set | Files | Tracked bytes |
|---|---:|---:|
| Fabric 26.4.1 | 147 | 2,200,696 |
| Fabric 26.4 (`src/`) | 143 | 2,188,997 |
| Fabric 26.3 | 117 | 1,994,733 |
| NeoForge 26.4.1 | 118 | 1,938,113 |
| NeoForge 26.4 | 117 | 1,939,441 |
| NeoForge 26.3 | 115 | 1,933,993 |

These source totals also do not show a 600–700 KB shortfall. They do show that older/platform-specific source sets are smaller, which warrants semantic code review. Binary JAR measurements are the better basis for the specific packaging-size question.

### Validation and remaining work

- Actions run #1945: all six target build jobs succeeded. The Chrome-friendly release job was skipped; no release was created by that job.
- All six downloaded JARs were opened and their entry paths, entry sizes, class counts, class byte totals, asset byte totals, and uncompressed totals were measured.
- This pass establishes artifact-size facts and identifies resource-path differences. It does **not** finish the method-level semantic audit, prove that every target's behavior matches Fabric 26.4.1, or establish in-game runtime behavior.
- The next parity work must map the reference's missing client-side classes (cursor deposit client, visual screen tracker/render hooks, belt deposit/withdraw helpers, input guard, and related payloads) to equivalent implementations in each platform target, then verify registration and server validation. Do not blindly copy Fabric classes or legacy JSON assets into NeoForge.
- Runtime verification remains outstanding for all six targets, especially the borrowed-tool chest/container restoration case, cursor-to-belt transfers, screen visual tracking, inventory rail interactions, and launcher restart.
