# Implementation status

## Implemented

- Trinkets Updated `legs/belt` equipment slot and belt item registration.
- Nine-slot belt inventory stored in the owning belt ItemStack's vanilla container component.
- Belt inventory GUI and nine-position radial selector.
- Manual item borrowing/return, per-slot Auto Return, bucket-stack handling, cached-item recovery, and selection restoration on death/disconnect/server shutdown. Borrowed items carry a tracking identity when moved within the inventory; radial returns use the same central return handler as other return paths and restore the item to its original belt slot. Ordinary inventory items are not accepted as radial returns.
- Automatic block-tool selection with Automatic / Manual / Passive modes.
- Right-click belt tool support for axes, hoes, shovels, brushes, and shears on supported targets.
- Protection for held-item native right-click actions, including eating, drinking, shields, projectiles, and buckets.
- Spyglass activation while aiming into open air, configurable delay, and a quiet period after projectile throws.
- Master belt power switch in settings and on the H key. Power off pauses automatic tool selection, right-click belt tools, automatic spyglass activation, and Auto Return; manually borrowed items remain in the hotbar until explicitly returned or power is restored. Manual belt access remains available.
- Punchy rendering compatibility path.
- GitHub Actions build workflow using Java 25.

## Latest verification

- Automatic selection now checks the belt before the rest of the inventory, so same-slot replacement is decided by server-side active-selection state rather than a client-synchronized tracking marker.
- Radial return can also resolve the selected slot's active borrow record if the tracking component is temporarily missing.
- These changes are awaiting GitHub Actions and in-game verification.
- No claim of in-game verification is made here. The developer should test the feature checklist below in a live 26.4 Fabric instance.

## In-game test checklist

- Confirm power defaults ON, persists after restart, and can be toggled from both settings and H.
- With power OFF, verify no automatic tool swaps, belt right-click tool actions, spyglass swaps, or Auto Return occur; B/R/manual borrowing should still work and borrowed items should stay in the hotbar when switching slots.
- Verify held food, potions, shields, bows/crossbows, projectiles, buckets, and blocks retain vanilla right-click priority.
- Verify belt shears work on sheep, mooshrooms, and snow golems while holding ordinary items and placeable blocks (e.g. oak planks), but never override buckets or other native right-click actions.
- Test rapid projectile sequences and the configured spyglass delay.
- Repeatedly mine blocks requiring different tools stored in the belt; verify each new tool replaces the previous borrowed tool in the same working hotbar slot and the previous tool returns to its original belt slot.
- Open R while holding a borrowed tool and click any empty radial slot; verify it returns to its original belt slot and the displaced hotbar stack is restored, including when the tracking component is temporarily unavailable.
- Verify ordinary untracked inventory items cannot be deposited through the radial selector, and occupied/incompatible belt slots cannot be overwritten.
- Test hoe/shovel switching, durability updates, buckets/maps, Auto Return ON/OFF, inventory-full behavior, death, disconnect/rejoin, and server shutdown.
- Check belt model alignment with different skins, player model mods, and Punchy enabled.

## Known limitations / follow-up

- Automated unit/integration coverage for inventory and interaction edge cases is still limited.
- Multiplayer behavior and all listed edge cases require in-game testing.
- Modded tool support depends on compatible item/block tags or vanilla correct-tool behavior.
- Exact model alignment can vary with player model, animation, and resource-pack combinations.
