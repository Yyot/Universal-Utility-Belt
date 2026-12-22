# NeoForge 26.3 Port Status

NeoForge 26.3 is an independent legacy API target being aligned with the Fabric 26.4.1 reference.

## Implemented on the current parity branch

- Borrowed-tool identity/lifecycle fixes and orphaned tracking-marker cleanup.
- Radial pouch swap payload and server-side validation.
- Native InventoryMenu pouch-content slots using the legacy 26.3 Slot API, plus inventory-screen layout integration, recipe-book positioning, screen input guard, and creative-inventory belt protection through registered mixins.
- F8 developer diagnostic screen, 1,200-entry in-memory log, Copy/Clear/Copy Server Log controls, and local ZIP exporter.
- F8 key registration and updater entry point.

These pouch slots expose belt contents. They are not a separate worn-belt equipment slot.

## Remaining implementation and validation

- Add live debug HUD and full inventory/slot visual tracker parity.
- Complete radial parity for server-confirmed deposit feedback, merge/drop candidates, occupied slots, ninth-slot/buckle behavior, and close animation.
- Port and validate generic cursor-on-belt deposit behavior.
- Audit settings, keybinds, recipes/tier rules, updater, tool interactions, payload registration, and optional compatibility integrations against Fabric 26.4.1.
- Validate legacy mixin application and inventory interactions in a live NeoForge 26.3 client.

## Verification

Actions run #1919 passed NeoForge 26.3 compilation and packaging smoke tests. Runtime behavior has not been validated in-game.
