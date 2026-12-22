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
