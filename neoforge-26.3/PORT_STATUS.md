# NeoForge 26.3 port status

The NeoForge 26.3 module is maintained independently from Fabric and from the NeoForge 26.4 modules so each target can use its own Minecraft/NeoForge APIs.

## Implemented in the parity port

- Identity-based borrowed-item tracking: each loan receives its own tracking ID stored on the borrowed stack.
- Multiple active loans and independent pending returns.
- Persistent player attachment data for active and pending loans, including copy-on-death behavior.
- Login restoration; logout, death, and server-shutdown return handling.
- Detachment when a borrowed stack leaves player-accessible storage (such as being placed in a chest), including when Auto Return is disabled.
- Pending-return completion when the tracked stack is picked up again.
- Pickup routing into cached displaced stacks before the remaining pickup is given to the inventory.
- Bucket transformation tracking repair and immediate return after vanilla bucket conversion.
- Original belt-slot return priority, compatible-stack merging, inventory fallback, and world drop fallback.
- Auto Return per belt slot, master power, permanent working slot validation, and automatic tool selection.
- Cached-item recovery and inventory/hotbar tool swap payloads.
- Fabric-aligned right-click target matching, held-item/placement priority, delayed tool borrowing, and interaction replay.
- Spyglass hold delay, projectile-consumption quiet period, and mining/right-click tool priority.
- Current settings screen controls and saved options, including crop protection.
- Inventory shortcut button above the offhand slot, reusing the existing belt sprite.
- Radial selector's existing layout/artwork, return-to-original-slot action, and release-to-close key behavior.
- Radial deposit of ordinary supported held items into a clicked empty belt slot; borrowed items continue returning to their original slot.

## Runtime validation still required

Compilation and packaging do not prove the item lifecycle works in a live world. The following in-game checks remain required before merging or publishing:

1. Borrow two different belt tools and verify each returns to its own belt slot.
2. With Auto Return disabled, move a borrowed tool into a chest; confirm the working slot is freed and the pending return survives logout/rejoin.
3. Retrieve the chest-stored tool and confirm it returns to the original belt slot.
4. Borrow empty and filled buckets, use them to transform, and verify the transformed bucket returns correctly.
5. Partially fill the displaced cached stack, pick up matching items, and verify pickup quantities route into the cache before the remainder enters inventory.
6. Test inventory-full fallback, compatible-stack merging, and dropped-item fallback.
7. Test permanent-slot enable/disable/reconfiguration while a tool is borrowed and while the reserved slot is occupied.
8. Test automatic mining selection, hoe/shovel mode, axes, brushes, and shears while preserving native item use and valid block placement.
9. Throw multiple projectiles and verify spyglass selection waits for the full quiet period.
10. Verify radial deposit of an untracked held tool (for example, a newly crafted diamond hoe or shears) into each empty slot; confirm occupied slots reject the deposit and borrowed tools still return to their original slot.
11. Verify crop protection, settings persistence, radial release-to-close, and the inventory belt shortcut.

Do not treat this module as runtime-validated until those checks pass in a real NeoForge client/server session.
