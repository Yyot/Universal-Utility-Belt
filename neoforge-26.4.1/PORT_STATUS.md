# NeoForge 26.4.1 port status

This module targets Minecraft 26.4.1 and NeoForge 26.4.1.0-beta. It is maintained independently from Fabric and the NeoForge 26.3/26.4 modules.

## Implemented

This module is copied from the current NeoForge 26.4 parity implementation, including identity-based borrowed-item tracking, persistent pending returns, bucket recovery, pickup routing, automatic tool selection, right-click tool use, spyglass behavior, settings, inventory shortcut, radial selector, and radial deposit of ordinary supported held items into empty belt slots.

The source and artwork are aligned with the 26.4 implementation. The module uses the 26.4.1-specific Minecraft and NeoForge development targets and metadata.

## Runtime validation still required

Compilation and packaging do not prove item lifecycle behavior in a live world. Test the following in a real 26.4.1 NeoForge client/server session before merging or publishing:

1. Borrow multiple belt tools and verify each returns to its original slot.
2. Move borrowed tools into a chest with Auto Return disabled; verify pending state survives logout/rejoin and returns when retrieved.
3. Verify empty and filled bucket transformations.
4. Verify pickup routing into cached displaced stacks, inventory remainder, full-inventory fallback, and dropped-item fallback.
5. Verify permanent working-slot changes while borrowed tools are active.
6. Verify automatic mining, hoe/shovel mode, axes, brushes, and shears while preserving native interactions and block placement.
7. Verify projectile quiet-period handling and spyglass priority.
8. Craft an untracked diamond hoe and shears, then deposit each into an empty radial slot; confirm occupied slots reject deposits and borrowed tools still return to their original slots.
9. Verify settings persistence, crop protection, radial release-to-close, and the inventory shortcut above the offhand slot.

Do not treat this module as runtime-validated until these checks pass in-game.
