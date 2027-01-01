# `review` branch: four fixes

Base: `e998a150`. Local commit: `fba541f0`, delivered as `review-four-fixes.patch`. **Not pushed, not compiled, not tested in game.**

## Warning before pushing
`build.yml` has a `publish-review-release` job. A push to `review` publishes a GitHub release if all six builds pass. You asked for no publishing, so disable that job first, or apply the patch on another branch and run the workflow manually.

## Problems found and how each is fixed

| Area | Problem | Fix |
|---|---|---|
| Build | Tooltip code calls `getWindow().getWindow()` and a two-argument `isKeyDown`; NeoForge's 26.x source shows neither, so a compile failure is very likely. | Uses `Minecraft.hasAltDown/ShiftDown/ControlDown`. |
| Pick Block | Every middle click was intercepted. "Recovered" meant a loan was processed, including loans not in hand. | Intercepts only when the held tool is borrowed; returns only that loan; reports success only when it left the hand. |
| Belt grid | Opened from pouch slots, not the belt; needed Ctrl+click; usable while unpinned; panel gaps counted as outside the screen. | Opens over the belt; pressing Ctrl pins; display-only until pinned; whole panel is inside; pin resets with a new inventory screen. |
| Hoe after placing | The check ran after the last block was gone. | A `useItemOn` hook latches on successful placement until right click is released. |
| Auto tool | After returning a tool it waited about 1 s before borrowing the next. | Continues as soon as the returned stack arrives. Manual-selection behavior unchanged. |

The grid uses real server-backed menu slots, so no new item-moving code was added.

## Files (in each of the six targets, under `src/main/`)

| Fix | Fabric | NeoForge |
|---|---|---|
| Pick Block | `MouseHandlerPickBlockMixin`, `UniversalUtilityBelt` | `NeoForgeClientEvents`, `NeoForgeNetwork`, `NeoForgeBorrowedToolManager` |
| Grid | `BeltTooltipState`, `AbstractContainerScreenBeltSlotsMixin` | `NeoForgeBeltTooltipState`, `NeoForgeContainerScreenPouchClickMixin` |
| Placement | `PlacementLatch`, `BlockPlacementLatchMixin`, `UniversalUtilityBeltClient`, mixins JSON | `PlacementLatch`, `NeoForgeBlockPlacementLatchMixin`, `NeoForgeBeltToolUseHandler`, mixins JSON |
| Auto tool | `UniversalUtilityBeltClient` | `NeoForgeAutoToolHandler` |

## Verification
- Inspection only. `git diff --check` is clean and the patch applies to `e998a150` with `git am`.
- No builds or tests ran (Minecraft downloads are blocked here). I could not read the workflow status.
- The `useItemOn` hook relies on the signature the mod already calls and a vanilla return type I did not check against source.

## Known limits
- Pressing and releasing right click again within one tick after placing may ignore that click.
- Pick Block bound to a keyboard key is not intercepted on either loader (unchanged).
- This traced the four areas mainly in the 26.4.1 builds; other targets were changed by pattern, with sample diffs read.

## In-game checklist (each target)
1. Middle click with nothing borrowed: picks at once. With a borrowed tool: first click returns it, second picks.
2. Alt+Shift over the belt: grid shows, clicks do nothing. Tap Ctrl: release all, deposit, withdraw and swap. Tap Ctrl again to close.
3. Check each tier's slot count, and that the radial menu shows the same contents.
4. Place the last block onto dirt or grass and keep holding: no tilling. Release, click again: tills.
5. Axe in hotbar, shovel in belt: chop, dig, chop. Repeat with a full inventory and Permanent Tool on.
