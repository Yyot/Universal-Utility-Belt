# UUB item ownership and parity audit

Commit audited: `b81253ca` (`develop`). Reference: Fabric 26.4.1. Report only: no new patch. Source reading and scripted comparison; **nothing built or run**.

## 1. Urgent: the last fixes are not in `develop`

Commit `b81253ca` adds six files that each contain only the line `package com.universalutilitybelt.mixin;`. It does not register them in any `mixins.json`, and has no NeoForge manager changes. A build can succeed anyway, so a green check says nothing here.

Still open on all affected targets: upgrade contents/name loss (UUB-01, UUB-04), NeoForge silent radial swap (UUB-03), NeoForge early pickup (UUB-07).

To apply the patch you already have (I checked that this sequence applies):

    git rm "*ShapedRecipeBeltUpgradeMixin.java"
    git apply --index UUB-correctness-fixes.patch
    git commit -m "Apply upgrade, swap and pickup fixes"

## 2. Findings

| ID | Severity | Status | Finding |
|---|---|---|---|
| UUB-01 | Critical | Suspected; fix not applied | Upgrade data copied only on result take; shift-click and Crafter may lose contents. |
| UUB-03 | Medium | Confirmed; not applied | NeoForge radial swap is silent and refuses marked stored tools. |
| UUB-04 | Medium | Confirmed; not applied | Crafting upgrade drops a custom belt name. |
| UUB-07 | High | Confirmed; not applied | NeoForge pickup routing runs before the pickup-delay check. |
| UUB-08 | Low | Open | Same routing ignores an item reserved for another player. |
| UUB-09 | Low | Confirmed in source | A number-key swap can put a borrowed, marked tool into a pouch. `clicked` only intercepts the cursor. No item loss found; the loan record can linger. |
| UUB-10 | Low | Confirmed in source | Fabric's hotbar tool swap accepts a borrowed tool; NeoForge refuses. The Fabric loan can then point at the old slot. |
| UUB-11 | Low | Confirmed in source | Saved loans survive death on NeoForge (`copyOnDeath`) but not Fabric. A tool left in a chest may not auto-return after death and a restart. |
| UUB-12 | Low | Confirmed in source | Fabric's `WithdrawFromBelt` and `StoreFromSlot` packets have server handlers but no sender. Unused code that still accepts packets. |

## 3. Item ownership lifecycle

| Stage | What the code does | Concern |
|---|---|---|
| Borrow | Marks the tool with a loan ID; the displaced stack is moved or saved with the loan. | None found |
| Hidden stack | Saved on the player; matching pickups merge into it and are saved. | UUB-07, UUB-08 |
| Use and slot change | Server tick returns or keeps the loan by Auto Return setting. | UUB-10 |
| Drop or chest | Loan becomes pending; the displaced stack is restored. Returns if the tool comes back. | If another player takes it, it becomes theirs; no duplicate found |
| Return | Issuing belt found by ID; falls back to inventory, then drop. | None found |
| Deposit and withdraw | Source reduced only by the amount accepted; uses the item's stacking hook on both loaders. | UUB-12 |
| Belt menu | Re-reads the belt before clicks and shift-clicks. | UUB-09 |
| Death, logout, shutdown | Loans are returned first. | UUB-11 |
| Client prediction | I found no direct inventory changes in the deposit client code or NeoForge client classes searched. | Creative mode not examined |

I found no new path that destroys or duplicates items in normal survival play. That is a reading result, not proof.

## 4. Six-target comparison of ownership code

- Fabric 26.4 matches 26.4.1 in the main class's static methods.
- Fabric 26.3 differs in small ways (braces, lookup style, order of assigning the belt ID); I saw no behavior change in the differences shown.
- NeoForge 26.4 matches 26.4.1 in the borrow manager's static methods.
- NeoForge 26.3 differs only in how it finds a carried belt (direct Trinkets lookup).
- The method comparison does not cover non-static code, network classes, or client input code in every target.

## 5. Not verified

- Builds, JAR contents, client or server launch, any in-game behavior.
- Images by eye, all hardcoded strings, radial rendering, combat, Pick Block, updater.
- Trinkets internals, creative mode, multiplayer races, other mods such as Traveler's Backpack.

This completes the ownership paths listed as unread last time. It is **not** the full line-by-line parity audit in your long prompt.

## 6. Order of work
1. Apply the existing patch, build all six, launch each.
2. Test shift-click and Crafter upgrades with throwaway items.
3. Then consider UUB-09 to UUB-12.
