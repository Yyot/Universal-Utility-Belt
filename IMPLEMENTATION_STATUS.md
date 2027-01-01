# Implementation Status — 2026-12-29

> **Note:** This report predates the combat settings and belt Mending changes. Its CI results and parity claims do not cover them.

## Branch and targets

- Active branch: `develop`
- Reference: Fabric 26.4.1
- Targets: Fabric 26.4, Fabric 26.4.1, Fabric 26.3, NeoForge 26.4.1, NeoForge 26.4, NeoForge 26.3

## Latest technical work

- Aligned NeoForge belt accessory equip/swap/failure behavior with Fabric, preserving the exact equipped stack identity.
- Fixed equipped-belt synchronization in NeoForge 26.4.
- Fixed exact owner-stack validation for NeoForge 26.3 belt menus.
- Enforced allow/deny rules before cursor, radial, and native deposit stack merges in NeoForge.
- Added identity-checked borrowed-tool return when the issuing belt is clicked onto the borrowed tool.
- Aligned G and Shift+G behavior across all six targets.
- Made NeoForge Pick Block respect the configured mouse binding.
- Ported Fabric debug filters, pause, copy/clear, inventory snapshot, tracking view, and scrolling to all NeoForge versions.
- Re-audited all six updaters; prevented stale-stage restart, added missing-install handling, guarded restart during active checks/downloads, and removed the fixed Modrinth install path.
- Reviewed the remaining 26.4/26.4.1 and 26.3 API-specific source differences in the core inventory, accessory, borrowing, deposit, key, radial, debug, and updater paths.

## Verification

- Latest six-target CI: [Run 52596442834](https://github.com/Yyot/Universal-Utility-Belt/actions/runs/52596442834)
- Fabric 26.4: pass
- Fabric 26.4.1: pass
- Fabric 26.3: pass
- NeoForge 26.4.1: pass
- NeoForge 26.4: pass
- NeoForge 26.3: pass
- Packaging smoke tests: pass
- Release publication: skipped as expected

## Remaining work

No known technical implementation gap remains from the latest parity audit. In-game verification is still pending and belongs to the user. Record each gameplay test with its loader/version and observed result; do not infer runtime success from a successful build.

## Requirements intentionally not outstanding

- The separate worn-belt leggings-hover indicator was removed from requirements.
- The Specialist Atlas rename was removed from requirements.
