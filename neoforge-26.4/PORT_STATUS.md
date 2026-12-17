# NeoForge 26.4 port status

This module is being ported natively; the Fabric implementation remains the behavioral reference.

## Implemented in this slice
- Native NeoForge deferred item registration for `universalutilitybelt:utility_belt`.
- Trinkets Updated `legs/belt` equip interaction (right-click from hand).
- Belt contents use the vanilla `DataComponents.CONTAINER` component, preserving the same data representation as Fabric.
- Tooltip reports the number of occupied belt slots.

## Still required before feature parity
- Native menu type, server menu opening, belt inventory/menu transfer rules, and the unchanged Fabric belt screen port.
- All key mappings and the radial/settings screens' client event/network adapters.
- All existing payload handlers and server-side belt selection/recovery state.
- Automatic tool selection, right-click tool interactions, spyglass timing, auto-return, power settings, pickup caching, and lifecycle recovery.
- In-game client/server testing on NeoForge 26.4.

Do not describe this module as feature-complete until the above systems are ported and verified.
