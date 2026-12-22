# NeoForge 26.4.1 Port Status

NeoForge 26.4.1 is the first NeoForge target being aligned to the Fabric 26.4.1 reference.

## Implemented on the current parity branch

- Server-side borrowed-tool identity and lifecycle fixes, including active/pending loan handling and orphaned marker cleanup.
- Radial pouch swap payload and server-side validation.
- Native InventoryMenu pouch-content slots backed by the equipped belt inventory resolver.
- Inventory screen positioning, recipe-book layout adjustment, screen input guard, and creative-inventory belt protection through registered mixins.
- Developer diagnostic log, F8 debug screen, copy/clear/server-log controls, local ZIP export, and updater entry point.
- Build and packaging smoke tests.

These pouch slots expose the belt's contents. They are not a separate worn-belt equipment slot.

## Remaining implementation and validation

- Complete radial behavior comparison: deposit confirmation, stack merge/drop candidates, occupied slot rejection, ninth-slot/buckle behavior, and close-state parity.
- Port the generic cursor-on-belt deposit behavior and confirm server-authoritative results.
- Compare settings, keybinds, recipes/tier rules, updater, tool interactions, payload registration, and optional compatibility integrations.
- Validate mixin application and pouch-slot behavior in a live NeoForge 26.4.1 client.
- Validate updater Actions-artifact download, checksum, staged replacement, and Modrinth restart.

## Verification

Actions run #1851 passed NeoForge 26.4.1 compilation and packaging smoke tests. Runtime mixin application, inventory interaction, borrowed-tool lifecycle, radial behavior, and updater behavior have not yet been validated in-game.
