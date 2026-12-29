# Implementation Status — 2026-12-29

## Current branch and verification

- Active branch: `develop`
- Reference: Fabric 26.4.1
- Targets: Fabric 26.4, Fabric 26.4.1, Fabric 26.3, NeoForge 26.4.1, NeoForge 26.4, NeoForge 26.3
- Latest verified CI: [Run 52591833853](https://github.com/Yyot/Universal-Utility-Belt/actions/runs/52591833853)
- CI head: `4bf2b3dc`
- Result: all six build jobs and packaging checks passed; release publication skipped as expected.

## Recent parity fixes

- Added NeoForge cursor-to-belt deposit handling and exact clicked-belt targeting.
- Added NeoForge inventory diagnostics and F7 visual screen tracing.
- Added NeoForge diagnostic ZIP export and F8 screen action.
- Fixed NeoForge borrowed-tool return when the carried belt is clicked on the borrowed item; return is identity-checked against the issuing belt.
- Enforced belt allow/deny rules before stack merges in NeoForge native item clicks, radial deposits, and cursor-to-belt deposits.
- Rejected cursor deposits when the active container menu is invalid.
- Aligned NeoForge G-key behavior with Fabric: G returns tracked borrowed tools; ordinary items are deposited through radial/inventory paths.
- Aligned NeoForge Pick Block interception with the user's configured mouse binding.

## Not yet certified

- Full line-by-line semantic review of all version-specific code differences in Fabric 26.3 and NeoForge 26.4/26.3.
- Decision on NeoForge's different fallback behavior when no accessory belt slot is available (NeoForge opens the belt menu; Fabric reports equip failure).
- Full debug-screen UI parity: NeoForge has core diagnostics and export actions, but Fabric's inventory/tracking views, filters, and pause controls are richer.
- Fresh updater audit.
- Runtime testing on all six targets.

## Gameplay test ownership

Gameplay testing is performed by the user. Do not mark a feature runtime-verified merely because Gradle/CI passes. Record the exact loader/version and test result when runtime feedback is provided.

## Requirements intentionally not outstanding

- The separate worn-belt leggings-hover indicator was removed from requirements.
- The Specialist Atlas rename was removed from requirements.
