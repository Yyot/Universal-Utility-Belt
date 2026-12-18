# NeoForge 26.3 port status

This is a native NeoForge 26.3 module. It is maintained separately from the 26.4 module because Minecraft 26.3 and 26.4 have different GUI, menu-slot, and screen-registration APIs. Both use Java 25.

## Ported

- Native NeoForge item, menu, payload, and client registration.
- Utility Belt item, recipe, creative-tab entry, wearable model, textures, translations, and Trinkets Updated slot data.
- Nine-slot belt inventory and belt screen.
- Inventory, deposit, radial selector, power, recovery, and settings keybinds.
- Automatic tool selection and supported belt right-click actions.
- Spyglass handling.
- Settings screen layout aligned with the current Fabric settings screen, including the 3×3 Auto Return controls, permanent working slot, spyglass delay, dirt-tool preference, and crop-protection toggle.
- Persistent local client settings, including per-slot Auto Return and crop protection.
- 26.3-specific GUI render pipeline, render method signatures, menu slot constructors, and RegisterMenuScreensEvent integration.

## Still not at full Fabric parity

- Full borrowed-item identity and multi-pending-return tracking.
- Persistent server-side borrowed-selection recovery across reconnects.
- Bucket transformation repair and cached-pickup routing.
- Spyglass projectile quiet-period parity.
- Live client/world and dedicated-server gameplay validation.

A successful Gradle build confirms compilation and packaging only. It does not establish runtime correctness. Keep this port separate from `main` until the remaining behavioral gaps are addressed and runtime testing passes.
