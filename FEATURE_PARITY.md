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
