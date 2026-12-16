# Implementation status

## Implemented

- Trinkets Updated `legs/belt` equipment slot and belt item registration.
- Nine-slot belt inventory stored in the owning belt ItemStack's vanilla container component.
- Belt inventory GUI and nine-position radial selector.
- Manual item borrowing/return, per-slot Auto Return, bucket-stack handling, cached-item recovery, and selection restoration on death/disconnect/server shutdown. Borrowed items carry a tracking identity when moved within the inventory; the radial menu can return them to a chosen compatible empty belt slot and restore their displaced hotbar stack. Ordinary inventory items are not accepted as radial deposits.
- Automatic block-tool selection with Automatic / Manual / Passive modes.
- Right-click belt tool support for axes, hoes, shovels, brushes, and shears on supported targets.
- Protection for held-item native right-click actions, including eating, drinking, shields, projectiles, and buckets.
- Spyglass activation while aiming into open air, configurable delay, and a quiet period after projectile throws.
- Master belt power switch in settings and on the H key. Power off pauses automatic tool selection, right-click belt tools, automatic spyglass activation, and Auto Return; manually borrowed items remain in the hotbar until explicitly returned or power is restored. Manual belt access remains available.
- Punchy rendering compatibility path.
- GitHub Actions build workflow using Java 25.

## Latest verification

- The borrowed-item tracking change passed GitHub Actions.
- The radial chosen-slot deposit implementation is awaiting its Actions build.
- No claim of in-game verification is made here. The developer should test the feature checklist below in a live 26.4 Fabric instance.

## In-game test checklist

- Confirm power defaults ON, persists after restart, and can be toggled from both settings and H.
- With power OFF, verify no automatic tool swaps, belt right-click tool actions, spyglass swaps, or Auto Return occur; B/R/manual borrowing should still work and borrowed items should stay in the hotbar when switching slots.
- Verify held food, potions, shields, bows/crossbows, projectiles, buckets, and blocks retain vanilla right-click priority.
- Verify belt shears work on sheep, mooshrooms, and snow golems while holding ordinary items and placeable blocks (e.g. oak planks), but never override buckets or other native right-click actions.
- Test rapid projectile sequences and the configured spyglass delay.
- Move a borrowed tool to hotbar slot 9, open R while holding it, and return it into a chosen empty belt slot; verify the tool is tracked from the new slot and the original displaced hotbar stack is restored.
- Verify ordinary untracked inventory items cannot be deposited through the radial selector, and occupied/incompatible belt slots cannot be overwritten.
- Test hoe/shovel switching, durability updates, buckets/maps, Auto Return ON/OFF, inventory-full behavior, death, disconnect/rejoin, and server shutdown.
- Check belt model alignment with different skins, player model mods, and Punchy enabled.

## Known limitations / follow-up

- Automated unit/integration coverage for inventory and interaction edge cases is still limited.
- Multiplayer behavior and all listed edge cases require in-game testing.
- Modded tool support depends on compatible item/block tags or vanilla correct-tool behavior.
- Exact model alignment can vary with player model, animation, and resource-pack combinations.
