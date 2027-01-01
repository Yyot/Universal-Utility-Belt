# `review` branch fixes, revision 2

Base: `review` at `e998a150`. **Not built, not run in game, not pushed.** `review` is untouched and nothing was published.

## Status
| Check | Result |
|---|---|
| Six-target build | **Not run.** Minecraft downloads are blocked here. No build links. |
| Automated tests | No behavior tests added: inventory and selection code needs Minecraft classes. |
| Syntax parse of changed Java (tree-sitter) | No new errors. This does not check types, names or mixin targets. |
| Patch | `git am` on `e998a150` reproduces my tree exactly. |
| In game | Nothing verified. |

## Problems in the first patch, and corrections
1. **Placement:** it treated any consumed block interaction as a placement. Now `BlockItem.place` is the signal; it succeeds only when a block is placed.
2. **Placement latch:** it was cleared inside tool-use code that returns early when the feature is off, so it could stay set and block right-clicks. A `Minecraft.tick` hook now clears it whenever the button is up.
3. **Auto tool:** after a returned tool, a slow sync could send the same borrow twice, and the second request returns it. The target is no longer cleared. The same applies to the older 1 s retry.
4. **Grid inventory:** the pouch slots re-read the belt only once per tick, so a radial change in the same tick could be overwritten (possible duplication or loss). This predates my patch. They now check on every access.
5. **Grid activation:** hovering any belt opened it. Now only the equipped belt or its pouches, and the pin clears when no belt is worn.

## How the four behaviors work
**Pick Block.** The client intercepts a middle click only when the main hand holds a borrowed tool. The server finds that exact loan by ID, returns it, and reports success only if the marked tool left the hand. Otherwise the click is passed on to vanilla.

| Case (from code reading) | Outcome |
|---|---|
| Original slot free | Displaced stack goes back there |
| Original slot occupied | Displaced stack goes to inventory, or drops; nothing is overwritten |
| Full inventory | Overflow drops at your feet |
| Pouch or belt missing | Tool goes to inventory or drops, not to the pouch; the click is still used up |
| Tool not borrowed | Vanilla picks on the first click |

**Grid.** Alt+Shift over the equipped belt expands it; pressing Ctrl pins or unpins; unpinned is look-only. Slots are real `InventoryMenu` slots, so clicks go through vanilla's server-side menu handling. Only your tier's slots are active.

**Placement.** A real placement latches belt tool use off until right click is released. This covers the last block and adjacent placement.

**Auto tool.** I traced both directions, including Permanent Tool: client asks to return, server restores the displaced stack, client picks the next tool. A held suitable tool stays. Both directions already existed; the changes are to timing and duplicate requests.

## Known limitations
- A tool you borrowed manually is not auto-returned, so auto switching waits on it.
- Mining a block no tool suits still returns an unsuitable borrowed tool (existing behavior).
- Auto selection may take over a hotbar slot holding another loan, including a manual one (existing server behavior).
- Release and re-press within one tick after placing may ignore that click.
- Pinned grid: pressing Ctrl for anything else, such as Ctrl+Q, also unpins it.
- The older 4-tick placement grace is still in the code.

## Files changed, per target
- **Fabric:** `UniversalUtilityBelt`, `UniversalUtilityBeltClient`, `BeltTooltipState`, `BeltInventoryResolver`, `PlacementLatch`, `BlockPlacementLatchMixin`, `PlacementSuccessMixin`, `PlacementReleaseMixin`, `AbstractContainerScreenBeltSlotsMixin`, `MouseHandlerPickBlockMixin`, mixins JSON.
- **NeoForge:** `NeoForgeBorrowedToolManager`, `NeoForgeNetwork`, `NeoForgeClientEvents`, `NeoForgeAutoToolHandler`, `NeoForgeBeltToolUseHandler`, `NeoForgeBeltTooltipState`, `NeoForgeBeltInventoryResolver`, `PlacementLatch`, the three `NeoForgePlacement*`/latch mixins, `NeoForgeContainerScreenPouchClickMixin`, mixins JSON.

## Publishing warning
A push to `review` runs `publish-review-release` if all six builds pass. Disable it before applying there.

## In-game tests still needed (each target)
1. Client launches (checks the mixin targets).
2. Middle click: borrowed, not borrowed, occupied original slot, full inventory.
3. Grid: look-only, pinned deposit, withdraw, swap, cursor stack, close and reopen, change tier and belt, radial change while open.
4. Place last block on dirt and hold: no till. Click again: tills. Open a chest while holding a block, then use the hoe.
5. Axe in hotbar, shovel in belt: chop, dig, chop; with Permanent Tool; on a lagged server.
