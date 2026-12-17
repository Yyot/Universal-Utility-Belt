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

These are desired targets, not yet verified build targets:

| Minecraft version | Fabric | Forge | NeoForge |
|---|---:|---:|---:|
| 1.21.1 | Investigate | Investigate | Investigate |
| 1.21.11 | Investigate | Investigate | Investigate |
| 26.2 | Investigate | Investigate | Investigate |
| 26.3 | Investigate | Investigate | Investigate |

Before marking any cell supported, verify that the Minecraft release, loader release, mappings/toolchain, required dependencies, and build plugins exist and are mutually compatible. Confirm the exact meaning and availability of the requested `1.21.11` target rather than silently substituting another patch version.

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
- [ ] Verify the complete loader/version/dependency matrix.
- [ ] Map current source files into shared behavior and loader integration.
- [ ] Choose and prove a Gradle multi-loader/version strategy.
- [ ] Implement and test one additional target before expanding the matrix.

No runtime source files, build files, metadata, or existing UI files have been changed as part of this foundation step.
