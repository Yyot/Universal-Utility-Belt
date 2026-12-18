# Implementation status

## Implemented

- Trinkets Updated `legs/belt` equipment slot and belt item registration.
- Nine-slot belt inventory stored in the owning belt ItemStack's vanilla container component.
- Belt inventory GUI and nine-position radial selector.
- Manual item borrowing/return, per-slot Auto Return, bucket-stack handling, cached-item recovery, and selection restoration on death/disconnect/server shutdown. Borrowed items carry a tracking identity when moved within the inventory; radial returns use the same central return handler as other return paths and restore the item to its original belt slot. Ordinary inventory items are not accepted as radial returns.
- Automatic block-tool selection uses one fixed selected hotbar working slot. If that slot is empty, an ordinary hotbar tool is moved into it; matching belt tools replace the current item in-place, and borrowed tools return to their original belt slots. Suitable tools found in other hotbar slots or the main inventory are swapped into the working slot rather than changing the selected slot.
- Right-click belt tool support for axes, hoes, shovels, brushes, and shears on supported targets.
- Protection for held-item native right-click actions, including eating, drinking, shields, projectiles, and buckets.
- Spyglass activation while aiming into open air, configurable delay, and a quiet period after projectile throws.
- Master belt power switch in settings and on the H key. Power off pauses automatic tool selection, right-click belt tools, automatic spyglass activation, and Auto Return; manually borrowed items remain in the hotbar until explicitly returned or power is restored. Manual belt access remains available.
- Punchy rendering compatibility path.
- GitHub Actions build workflow using Java 25.

## Latest verification

- Automatic tool selection now keeps the selected hotbar slot fixed even when using a suitable tool already in another hotbar slot; ordinary hotbar tools are swapped into the working slot instead of changing the selected slot.
- Plain hotbar swaps skip borrowed stacks so their server-side tracking identity and return record are not broken.
- Automatic belt-tool selection now ranks suitable tools by actual block-breaking speed. Among tools within 5% of the fastest speed, it prefers the tool with the most remaining durability; non-damageable tools count as full durability.
- Belt tools replace the current working-slot item in-place; the borrowed tool returns to its original belt slot when replaced or returned.
- The latest fixed-working-slot change is committed, but no GitHub Actions run was reported for that commit. Compilation and in-game behavior still need verification.
- No claim of in-game verification is made here. The developer should test the feature checklist below in a live 26.4 Fabric instance.

## In-game test checklist

- Confirm power defaults ON, persists after restart, and can be toggled from both settings and H.
- With power OFF, verify no automatic tool swaps, belt right-click tool actions, spyglass swaps, or Auto Return occur; B/R/manual borrowing should still work and borrowed items should stay in the hotbar when switching slots.
- Verify held food, potions, shields, bows/crossbows, projectiles, buckets, and blocks retain vanilla right-click priority.
- Verify belt shears work on sheep, mooshrooms, and snow golems while holding ordinary items and placeable blocks (e.g. oak planks), but never override buckets or other native right-click actions.
- Test rapid projectile sequences and the configured spyglass delay.
- Repeatedly mine blocks requiring different tools stored in the belt; verify the selected hotbar slot never changes, each new tool replaces the previous borrowed tool in-place, and the previous borrowed tool returns to its original belt slot. Also test with the working slot empty, an ordinary tool in another hotbar slot, and a suitable tool in the main inventory.
- Open R while holding a borrowed tool and click any empty radial slot; verify it returns to its original belt slot and the displaced hotbar stack is restored, including when the tracking component is temporarily unavailable.
- Verify ordinary untracked inventory items cannot be deposited through the radial selector, and occupied/incompatible belt slots cannot be overwritten.
- Test hoe/shovel switching, durability updates, buckets/maps, Auto Return ON/OFF, inventory-full behavior, death, disconnect/rejoin, and server shutdown.
- Check belt model alignment with different skins, player model mods, and Punchy enabled.

## Known limitations / follow-up

- Automated unit/integration coverage for inventory and interaction edge cases is still limited.
- Multiplayer behavior and all listed edge cases require in-game testing.
- Modded tool support depends on compatible item/block tags or vanilla correct-tool behavior.
- Exact model alignment can vary with player model, animation, and resource-pack combinations.


## Smart tool priority update

- Implemented: automatic belt-tool ranking includes the vanilla Efficiency mining-speed bonus (`level² + 1` when base destroy speed exceeds 1).
- Implemented: a suitable tool already in the working hand is only kept when it is within 5% of the best belt tool's effective speed.
- Implemented: durability remains the tie-breaker among belt tools within 5% of the fastest effective speed.
- Needs in-game testing: confirm Efficiency V diamond beats unenchanted netherite when its effective mining speed is higher, and confirm equivalent-speed tools prefer the healthier tool.
- Build/CI: not yet verified for this commit.


## Crop harvest tool stability

- Implemented: after a crop is targeted, a 12-tick grace period suppresses ALL automatic tool swaps, regardless of which block the crosshair lands on after the crop breaks.
- Protection clears when attack is released or the grace period expires; brief crosshair misses do not cancel it.
- Needs in-game testing: harvest mature crops while holding attack and confirm the hoe stays selected; then deliberately mine nearby dirt/farmland and confirm shovel selection still works.


## Brush target detection

- Implemented: belt brush matching now checks Minecraft's `BrushableBlock` type instead of the unrelated Sniffer-diggable block tag. This covers suspicious sand and suspicious gravel.
- Needs in-game testing: hold right-click while targeting suspicious sand and suspicious gravel with a brush stored in the belt; verify the brush is borrowed and the vanilla brushing interaction progresses normally.
