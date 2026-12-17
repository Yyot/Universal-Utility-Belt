# Multi-loader compatibility plan

## Safety boundary

This work is being developed on `compat/multiloader-foundation`, branched from the existing `main` commit. Do not merge this branch into `main` until the compatibility work is reviewed and the supported build matrix passes.

The existing Fabric implementation is the behavioral reference. This foundation commit does not move, rename, or rewrite runtime source files. In particular:

- Preserve the belt inventory screen and radial wheel exactly: no layout, rendering, input, control, or behavior changes without explicit user approval.
- Preserve the nine-slot utility-only inventory, item filtering, borrow/return tracking, automatic tool selection, Auto Return, power switch, spyglass behavior, and recovery paths.
- Keep Trinkets Updated integration working on the existing Fabric target until a tested replacement/adapter exists.
- Do not make the Upgrades expansion or Universal Quiver a dependency of the core belt.

## Existing baseline (inspected on 2026-12-17)

- One Fabric/Loom Gradle build.
- Minecraft target configured as 26.4.
- Java toolchain and compiler release configured as 25.
- Fabric Loader and Fabric API are direct dependencies.
- Trinkets Updated is a direct dependency and provides the current `legs/belt` equipment slot.
- Fabric metadata and Fabric mixin configuration are currently in `src/main/resources`.
- GitHub Actions currently builds one Fabric configuration on Java 25.

The current main head used to create this branch was `1c76570c5eff3729f3b016676627d506d5cda7bc`.

## Requested target matrix

Initial release/dependency research confirms that all four requested Minecraft version labels are real targets and that loader distributions exist for the requested families. This is **not** a claim that this mod builds or runs on those targets yet.

| Minecraft version | Fabric | Forge | NeoForge |
|---|---|---|---|
| 1.21.1 | Release confirmed | Release confirmed | Release/dependency listed; verify exact toolchain |
| 1.21.11 | Release confirmed | Release confirmed | Release confirmed |
| 26.2 | Release confirmed | Release confirmed | Release/dependency listed; verify exact toolchain |
| 26.3 | Release confirmed | Release confirmed | Release/dependency listed; verify exact toolchain |

### Accessory API findings

- **Fabric 1.21.1:** the original Trinkets project has a 1.21–1.21.1 Fabric release (3.10.0).
- **Fabric + NeoForge 1.21.11 and 26.2/26.3:** Trinkets Updated lists these version families and both loaders. Its project description says the API is intended to be used the same way on Fabric and NeoForge.
- **Forge:** Trinkets Updated does not list Forge. Curios API lists Fabric, Forge, and NeoForge support, including 1.21–1.21.1, 1.21.4–1.21.11, 26.2, and 26.3.
- **Important:** do not assume these APIs are drop-in replacements. The current belt uses Trinkets Updated's `legs/belt` slot and may depend on its slot rendering, screen integration, component access, and lifecycle behavior. Inspect the actual source call sites and compare the APIs before selecting an adapter. A shared Curios-based route is worth evaluating, but it must not change the current Fabric experience or either existing belt screen.

### Java/toolchain split

- Minecraft 1.21.x targets use Java 21.
- Minecraft 26.x targets use Java 25; NeoForge's 26.1 migration documentation explicitly records the Java 25 toolchain change.
- Keep Java/toolchain selection per version family rather than forcing the current Java 25 setup onto older 1.21.x builds.

### Research references

- [Trinkets Updated compatibility and developer notes](https://modrinth.com/project/XaT8sLP6)
- [Original Trinkets 1.21.1 release](https://modrinth.com/mod/trinkets/version/3.10.0)
- [Curios API compatibility](https://modrinth.com/mod/curios)
- [Forge 1.21.1 downloads](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.21.1.html)
- [Forge 1.21.11 downloads](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.21.11.html)
- [Forge 26.2 downloads](https://files.minecraftforge.net/net/minecraftforge/forge/index_26.2.html)
- [Forge 26.3 downloads](https://files.minecraftforge.net/net/minecraftforge/forge/?k=articleforge&top=)
- [NeoForge 1.21.11 setup documentation](https://docs.neoforged.net/docs/1.21.11/gettingstarted/)
- [NeoForge 26.1 Java 25 migration primer](https://docs.neoforged.net/primer/docs/26.1/)

Before marking any cell supported, verify exact loader/plugin versions, mappings, dependency artifacts, and build success together. The source and runtime behavior still need validation for every cell.

## Architecture direction

Avoid maintaining three independent copies of the belt's gameplay logic. Separate stable domain behavior from loader and Minecraft-version integration.

### Shared behavior (candidate extraction)

- Belt inventory rules and utility-only allow/deny filtering.
- Slot model and item-stack validation.
- Borrow/return identity and recovery state.
- Automatic tool ranking and working-slot policy.
- Auto Return and master power semantics.
- Spyglass decision logic and configurable timing.
- Data/configuration rules that do not depend on loader APIs.

Extraction must be incremental. Keep the current Fabric implementation compiling and behaviorally equivalent at every stage.

### Loader adapters

Loader-specific code should own only the integration points that genuinely differ:

- Mod entrypoints and item/component registration.
- Equipment/accessory slot registration.
- Events, lifecycle hooks, and networking.
- Key mappings and client initialization.
- Screen/render registration and mixin hooks where unavoidable.
- Loader metadata and dependency declarations.

### Equipment-slot compatibility

This is the primary architectural risk. The current belt is worn through Trinkets Updated's `legs/belt` slot. Fabric, Forge, and NeoForge may not share the same accessory API or slot conventions.

Investigate supported accessory APIs for each loader/version and design a narrow equipment adapter. Do not silently replace the belt with an inventory-only item or remove its wearable functionality. Any unavoidable difference in slot placement or player-facing behavior must be presented for approval before implementation.

### Minecraft-version adapters

Minecraft 1.21.x and 26.x may differ in mappings, item components, registries, rendering, networking, and Java requirements. Keep version-specific compatibility isolated rather than spreading version checks through shared gameplay logic.

## NeoForge 26.4 build baseline

- Target: Minecraft 26.4, Java 25.
- NeoForge template: ModDevGradle 2.0.150.
- Current official MDK template version observed: NeoForge 26.4.0.34-beta.
- Accessory dependency candidate: Trinkets Updated 4.3.1+26.4, whose release lists both Fabric and NeoForge and notes a NeoForge support fix.
- NeoForge 26.4 remains beta; pin a known build for reproducibility and update it deliberately after CI/runtime checks.
- Keep this as an independent build directory so the root Fabric/Loom build remains unchanged.

Research sources: [NeoForge 26.4 MDK](https://github.com/NeoForgeMDKs/MDK-26.4-ModDevGradle), [Trinkets Updated 26.4.1 release page](https://modrinth.com/mod/trinkets-updated/version/vL6jFN3i), [NeoForge setup documentation](https://docs.neoforged.net/docs/gettingstarted/).

## Source-boundary inventory (initial pass)

A recursive tree and focused source inspection on the compatibility branch found the following integration boundaries:

- `UniversalUtilityBelt.java`: Fabric mod entrypoint, registration, server lifecycle/tick/death/disconnect hooks, Fabric networking, persistent attachments, and direct Trinkets lookup of `legs/belt`.
- `UtilityBeltItem.java`: directly implements Trinkets callback behavior and equips/reads the `legs/belt` inventory.
- `BeltRightClickHandler.java`: Fabric block/entity use callbacks and direct Trinkets slot lookup.
- `UniversalUtilityBeltClient.java`: Fabric client entrypoint, key mappings, client tick, client networking, menu registration, and Trinkets slot lookup.
- `RadialMenuScreen.java`: directly sends Fabric client payloads. Its drawing/layout and interaction code are user-protected and must not be edited without approval.
- `BeltScreen.java`, `BeltSettingsScreen.java`, and `BeltContainer.java`: existing inventory/settings UI and menu behavior. Treat as frozen during loader work unless the user explicitly authorizes a UI change.
- `network/*Payload.java`: payload records use Minecraft custom-payload codecs; registration and send/receive plumbing are Fabric-specific in the current entrypoints.
- `inventory/BeltInventory.java`: candidate common gameplay/data code; it uses vanilla item-container components and should be checked for 1.21.x versus 26.x API differences before sharing.
- `client/compat/PunchyCompat.java` and the mixin configuration: client integration requiring separate compatibility review.

### First-port recommendation

Start with **NeoForge 26.4**, as requested. The official NeoForge 26.4 MDK uses ModDevGradle 2.0.150 and Java 25; its current template lists NeoForge 26.4.0.34-beta. Trinkets Updated 4.3.1+26.4 explicitly lists Fabric + NeoForge and says its NeoForge support was fixed. This is a strong foundation, but the Utility Belt source still needs a loader port and a real build/runtime verification. Keep the existing Fabric 26.4 build and its Loom configuration untouched.

Forge should be a separate adapter using a verified Forge-compatible accessory API (Curios is the leading candidate). Do not try to force Fabric/NeoForge Trinkets classes into Forge. For Fabric 1.21.1, evaluate the original Trinkets 3.10.0 API separately from Trinkets Updated.

## Suggested project layout (proposal only)

The final Gradle layout should be selected after dependency/API research. A likely direction is:

- `common/`: loader-neutral gameplay rules and data.
- `fabric/`: Fabric entrypoints, metadata, slot integration, events, client hooks.
- `forge/`: Forge entrypoints, metadata, slot integration, events, client hooks.
- `neoforge/`: NeoForge entrypoints, metadata, slot integration, events, client hooks.
- Version-specific source sets or narrowly scoped compatibility modules only where APIs truly diverge.

Do not create empty modules or migrate packages merely to match this sketch. First prove the build tooling and dependency coordinates for the target matrix.

## Implementation sequence

1. **Compatibility research:** verify release availability, Java requirements, mappings, loader build plugins, accessory APIs, and dependencies for every requested matrix cell.
2. **Adapter boundary:** identify the smallest set of loader-specific calls in the existing source. Document them before moving code.
3. **Build foundation:** add an isolated Gradle/module setup on this branch while retaining the current Fabric target as a green baseline.
4. **First port:** bring up one additional loader/version combination and verify belt equipment, persistence, input, inventory behavior, and client UI.
5. **Shared extraction:** move only proven loader-neutral behavior into common code; keep UI untouched.
6. **Expand matrix:** add the remaining combinations one at a time, with CI jobs per loader/version and required dependency set.
7. **Release gate:** require clean builds and documented in-game tests for each supported combination before publishing or merging.

## Verification requirements

A successful Gradle build proves compilation/package generation only. Each matrix cell also needs in-game checks for:

- Equipping and removing the belt in the intended slot.
- Saving/reloading belt contents and preserving utility-only restrictions.
- Borrowing and returning items, including full inventory and disconnect/death recovery.
- Automatic tool selection, crop-harvest stability, and Auto Return.
- Power toggle, right-click tool actions, and spyglass behavior.
- Both existing screens opening, rendering, navigating, and closing exactly as before.
- Dedicated server startup and multiplayer behavior where supported.

## Current status

- [x] Create an isolated compatibility branch from the inspected main head.
- [x] Record the existing implementation baseline and safety boundaries.
- [x] Confirm requested Minecraft version labels and locate loader/accessory API releases for the requested families.
- [ ] Verify exact Gradle plugin, mappings, dependency coordinates, and build compatibility for every matrix cell.
- [x] Perform an initial source-boundary inventory without moving or editing runtime code.
- [ ] Complete the call-site/API mapping and define the adapter interfaces.
- [ ] Choose and prove a Gradle multi-loader/version strategy.
- [ ] Implement and test one additional target before expanding the matrix.

The NeoForge bootstrap now lives in `neoforge-26.4/` with its own ModDevGradle 2.0.150 build, Java 25 toolchain, NeoForge 26.4.0.34-beta target, and Trinkets Updated 4.3.1+26.4 dependency. CI now has a separate NeoForge build job. This is only a loader/build bootstrap: it does not yet contain the belt item, wearable slot, inventory, networking, automation, or screens. Root Fabric build files and all existing Fabric runtime/UI source remain untouched. The first CI run must pass before this scaffold is treated as a verified build.
