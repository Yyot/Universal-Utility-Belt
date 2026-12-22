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

The updater queries completed successful GitHub Actions workflow runs across branches, sorts them newest-first, and requires the exact artifact name for the installed loader and Minecraft version. It does not substitute an older artifact when the newest successful run lacks the required target. The downloaded archive must contain exactly one matching runtime JAR and a `SHA256SUMS` entry that verifies before the update can be staged.

The verified file is staged as `universalutilitybelt.update` in the active instance's `mods` directory. It deliberately has no `.jar` extension while Minecraft is running, so it cannot be discovered as a second mod. The running JAR is never overwritten. On supported Modrinth profiles, the restart helper installs the staged file after Minecraft exits and relaunches the active instance; other launchers keep the verified file staged for manual installation.

The network client uses a 10-second connection timeout, a 30-second metadata request timeout, and a 90-second artifact download timeout. The Actions-artifact download path still requires live in-game testing on each loader/version combination.

## Current source-audit status (not a parity declaration)

Fabric 26.4.1 is the reference implementation. The current branch is still in progress:
- Fabric 26.3 is missing multiple current inventory, diagnostic, radial, and borrowed-tool features.
- NeoForge 26.4.1 has a custom-rendered pouch rail rather than full vanilla menu-slot interactions, and its radial and diagnostic behavior still have gaps.
- NeoForge 26.4 and 26.3 are missing newer 26.4.1 inventory, diagnostics, and interaction features.
- NeoForge runtime parity has not been validated in-game.
## Validation

The updater implementation queries completed successful GitHub Actions runs across branches, selects the newest run, requires the matching loader/version artifact, and verifies the JAR against `SHA256SUMS`. HTTP requests use a 10-second connection timeout, a 30-second metadata timeout, and a 90-second artifact-download timeout. These source-level properties do not prove that the Actions artifact download or launcher restart works in a live game.

Packaging smoke tests verify required classes, payloads, resources, and manifests. Compilation and packaging checks do not prove feature parity or runtime behavior. All six targets must pass their build and packaging checks, followed by loader/version-specific in-game testing, before the project can be declared feature-complete.
