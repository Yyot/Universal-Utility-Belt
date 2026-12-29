# Feature Parity Matrix — 2026-12-29

Reference implementation: Fabric 26.4.1.

| Area | Fabric 26.4 | Fabric 26.4.1 | Fabric 26.3 | NeoForge 26.4.1 | NeoForge 26.4 | NeoForge 26.3 |
|---|---|---|---|---|---|---|
| Core belt/item registration | Reference-equivalent | Reference | API-adapted source present | Implemented; review ongoing | Implemented; review ongoing | Implemented; review ongoing |
| Tier capacity and locked pouches | Present | Present | Present | Present | Present | Present |
| Recipes and resource paths | Present | Reference | Present | Present | Present | Present |
| Borrow/return tracking | Present | Reference | Present; API-adapted | Present; return-path fixes applied | Present; return-path fixes applied | Present; return-path fixes applied |
| Cursor/radial/native deposits | Present | Reference | Present; API-adapted | Deposit validation and return fixes applied | Deposit validation and return fixes applied | Deposit validation and return fixes applied |
| Creative belt pickup | Present | Reference | Present | Vanilla creative handling retained | Vanilla creative handling retained | Vanilla creative handling retained |
| Pick Block cache-first | Present | Reference | Present | Configured-key matching fixed | Configured-key matching fixed | Configured-key matching fixed |
| Inventory diagnostics | Present | Reference | Present | Ported | Ported | Ported |
| Visual screen tracing | F7 | F7 | F7/API-adapted | F7 | F7 | F7 |
| F8 debug screen | Full diagnostics UI | Reference | API-adapted | Compact diagnostics UI + ZIP export | Compact diagnostics UI + ZIP export | Compact diagnostics UI + ZIP export |
| Updater | Previously audited | Previously audited | Previously audited | Previously audited | Previously audited | Previously audited |
| Build/packaging | Pass | Pass | Pass | Pass | Pass | Pass |
| In-game verification | Pending | Partial user testing | Pending | Pending | Pending | Pending |

## Important qualifications

- Fabric 26.4 and 26.4.1 Java/resource content is identical except loader metadata.
- Fabric 26.3 and NeoForge versions use version-specific APIs; source identity is not the parity criterion.
- The latest six-target CI run is [52591833853](https://github.com/Yyot/Universal-Utility-Belt/actions/runs/52591833853), head `4bf2b3dc`.
- A green build is not runtime proof.
- NeoForge's fallback when the accessory slot is unavailable differs from Fabric and still needs a product decision.
- NeoForge's debug screen is not yet a full UI feature-for-feature port of Fabric's richer diagnostics screen.
- Full semantic review of every version-specific source difference is still in progress.
