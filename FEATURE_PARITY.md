# Feature Parity Matrix — 2026-12-29

> **Note:** This report predates the combat settings and belt Mending changes. Its CI results and parity claims do not cover them.

Reference: Fabric 26.4.1.

| Area | Fabric 26.4 | Fabric 26.4.1 | Fabric 26.3 | NeoForge 26.4.1 | NeoForge 26.4 | NeoForge 26.3 |
|---|---|---|---|---|---|---|
| Core belt identity and inventory | Pass | Reference | API-adapted | Pass | Pass | Pass |
| Tier capacity and locked pouches | Pass | Reference | Pass | Pass | Pass | Pass |
| Recipes and resources | Pass | Reference | Pass | Pass | Pass | Pass |
| Accessory equip and belt swap | Pass | Reference | Pass | Pass | Pass | Pass |
| Borrow/return tracking | Pass | Reference | Pass | Pass | Pass | Pass |
| Cursor, radial, native deposits | Pass | Reference | Pass | Pass | Pass | Pass |
| Allow/deny validation on merges | Pass | Reference | Pass | Pass | Pass | Pass |
| Shift+G cursor deposit | Pass | Reference | Pass | Pass | Pass | Pass |
| Creative inventory pickup path | Pass | Reference | Pass | Pass | Pass | Pass |
| Pick Block cache-first | Pass | Reference | Pass | Pass | Pass | Pass |
| Inventory diagnostics | Pass | Reference | Pass | Pass | Pass | Pass |
| F7 visual screen tracing | Pass | Reference | API-adapted | Pass | Pass | Pass |
| F8 debug filters and views | Pass | Reference | API-adapted | Pass | Pass | Pass |
| Updater artifact/SHA/restart safeguards | Pass | Reference | Pass | Pass | Pass | Pass |
| Build and packaging checks | Pass | Pass | Pass | Pass | Pass | Pass |
| In-game runtime verification | Pending | Partial user testing | Pending | Pending | Pending | Pending |

## Verification notes

- Fabric 26.4 and 26.4.1 source/resources are identical except `fabric.mod.json`.
- NeoForge 26.4 and 26.4.1 were aligned for accessory synchronization, radial close behavior, key actions, and debug-screen controls.
- NeoForge 26.3 uses older Trinkets and screen APIs; exact belt-owner validation and equip/swap behavior have been aligned.
- Updater checks use successful Actions artifacts across branches, exact target artifact names, SHA-256 verification, non-JAR staging, and active Modrinth profile relaunch discovery.
- Latest six-target CI run: [52596442834](https://github.com/Yyot/Universal-Utility-Belt/actions/runs/52596442834).
- CI does not prove gameplay behavior. Runtime tests remain the user's responsibility.

Removed from the requirements and intentionally not outstanding: the worn-belt leggings-hover indicator and the Specialist Atlas rename.
