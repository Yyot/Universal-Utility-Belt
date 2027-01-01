# UUB correctness fixes: report

**Base commit:** `9b6e555cac00bca2bc7517eaebcda92f8dd2528c` (`develop`, unchanged on the remote when the patch was made).
**Patch:** `UUB-correctness-fixes.patch`, 15 files.
**Build status: NOT BUILT, NOT TESTED.** Minecraft and loader Maven hosts were unreachable.

## Findings ledger

| ID | Severity | Status | Result |
|---|---|---|---|
| UUB-01 | Critical | Suspected (static) | Upgrade data was copied only when the result was taken, which shift-click and Crafter can bypass. Fixed. |
| UUB-02 | High | **Not a defect** (my earlier finding was wrong) | Both loaders find the issuing belt by an ID in the belt's data. Keeping that data (UUB-01) keeps loans attached. No separate change. |
| UUB-03 | Medium | Confirmed | NeoForge radial swap was silent and refused marked stored tools. Fixed to match Fabric. |
| UUB-04 | Medium | Confirmed in source | Crafting upgrades did not copy a custom name. Fixed with UUB-01. |
| UUB-07 | High | Confirmed (NeoForge source) | NeoForge pickup routing ran before the pickup-delay check, so freshly dropped items could be pulled into the stack set aside by a borrow. Fixed. |
| UUB-08 | Low | Open | NeoForge pickup routing still does not check an item reserved for another player. I found no public accessor to use safely. |
| UUB-09 | Low | Suspected, not fixed | A number-key swap in the belt screen may place a borrowed (marked) tool into a pouch. No item loss found; test before changing. |

## Fixes

1. **Upgrade data (all six):** a new `ShapedRecipeBeltUpgradeMixin` copies contents, custom data and custom name in `ShapedRecipe.assemble`. No empty-belt restriction. The older take-time mixin stays for Fabric loan snapshots.
2. **Radial swap (NeoForge):** adds the four Fabric messages and removes a leftover borrow mark from a stored tool on swap.
3. **Pickup routing (NeoForge):** skips items with a pickup delay, or ones another handler has refused.

## Signature evidence
NeoForge's own patches for 26.3 and 26.4.1 show `assemble(CraftingInput)` on `ShapelessRecipe`. I inferred that `ShapedRecipe` matches, and that 26.4 does too. The injection uses `require = 1`, so a mismatch should fail loudly at startup.

## Modified files
For each of `fabric-26.3`, `fabric-26.4`, `fabric-26.4.1` (under `src/main/`):
- `java/com/universalutilitybelt/mixin/ShapedRecipeBeltUpgradeMixin.java` (new)
- `resources/universalutilitybelt.mixins.json`

For each of `neoforge-26.3`, `neoforge-26.4`, `neoforge-26.4.1`:
- `java/com/universalutilitybelt/mixin/NeoForgeShapedRecipeBeltUpgradeMixin.java` (new)
- `java/com/universalutilitybelt/NeoForgeBorrowedToolManager.java`
- `resources/universalutilitybelt.mixins.json`

## Item ownership and transfer audit
Read mainly in the 26.4.1 modules. Other targets were covered by pattern checks, not line-by-line reading.

| Path | What I saw |
|---|---|
| Borrow (NeoForge) | Displaced stack is moved or saved with the loan; loans persist through death and relog. |
| Return (NeoForge) | Falls back to inventory or drop if the belt or pouch is unavailable. |
| Deposit (Fabric `BeltDeposit`, NeoForge) | Source is reduced only by the amount stored. |
| Belt menus (both) | Re-read the belt before clicks and shift-clicks. |
| Ground pickup | Fabric runs after vanilla's checks. NeoForge did not (UUB-07). |
| Mending | Writes the belt data directly; the menu re-read covers later clicks. |
| Not read fully | Fabric borrow and return bodies, permanent-slot setup, client prediction, shutdown handling. |

So this is **not a complete ownership audit**, and it does not rule out other duplication or loss.

## Parity matrix

F = Fabric, N = NeoForge.

| Behavior (source only) | F 26.3 | F 26.4 | F 26.4.1 | N 26.3 | N 26.4 | N 26.4.1 |
|---|---|---|---|---|---|---|
| Upgrade keeps data and name | fixed | fixed | fixed | fixed | fixed | fixed |
| Loans found by belt ID | yes | yes | yes | yes | yes | yes |
| Radial swap messages | present | present | reference | fixed | fixed | fixed |
| Pickup respects delay | existing | existing | reference | fixed | fixed | fixed |

## Verification performed
- `git diff --check`: clean.
- Patch applied to a fresh checkout of the base commit; resulting tree identical.
- Mixin JSON files parse.
- No builds or automated tests ran. The repo's smoke test needs built JARs.

## Runtime tests still required (each target)
1. Launch client and dedicated server.
2. Upgrade a filled, renamed belt by normal click, shift-click and Crafter; check contents and name. Include the netherite smithing upgrade.
3. Borrow a tool, upgrade the belt, then return the tool.
4. NeoForge: borrow while holding blocks, drop more of the same blocks, confirm they stay on the ground until the delay ends.
5. NeoForge: radial swap in each refusal case and one success.
6. UUB-09: number-key a borrowed tool into a pouch.
