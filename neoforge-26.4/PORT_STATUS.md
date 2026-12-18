# NeoForge 26.4 port status

This is a native NeoForge module. The Fabric implementation remains the behavioral reference and has not been modified.

## Implemented in the current NeoForge build
- NeoForge mod entrypoint and deferred item/menu registration.
- Utility Belt item, crafting recipe, creative-tab entry, item/wearable models, textures, translations, and Trinkets Updated slot data.
- Wearable `legs/belt` slot integration and right-click equipping.
- Nine-slot belt storage backed by the vanilla `DataComponents.CONTAINER` component.
- Belt inventory menu with the same nine-slot arrangement and existing belt background.
- B/G/R/H/V controls: open inventory, deposit held stack, radial selector, master power, and borrowed-tool recovery.
- Radial borrowed-tool selection with displaced hotbar-stack restoration and return on hotbar change.
- Automatic mining-tool selection from belt contents, including Efficiency-adjusted speed ranking and durability tie-breaking.
- Automatic spyglass borrowing while holding use at open sky (default eight-tick delay).
- Belt-sourced right-click axe/hoe/shovel/brush actions and shears interactions.
- Return of borrowed tools on logout, death, and server shutdown.
- Native NeoForge payload registration and client/server networking.

## Still not at full Fabric parity
- K settings screen and its full set of controls.
- Per-slot Auto Return configuration and persistence.
- Permanent working-slot configuration.
- Spyglass projectile quiet-period tracking and configurable delay.
- Full borrowed-item identity tracking, bucket transformation repair, and cached-pickup routing.
- Runtime validation in a real NeoForge 26.4 client/world and dedicated server.

A successful Gradle/CI build confirms compilation and packaging only. It does not prove runtime gameplay correctness. Do not merge this branch into `main` until in-game tests pass and the user approves.
