# Fabric 26.3 Port Status

Fabric 26.3 is an independent compatibility target. It builds, but it is not yet a feature-complete mirror of the Fabric 26.4.1 reference.

## Current state

- Minecraft 26.3, Fabric Loader 0.19.5, Fabric API 0.169.4+26.3, Trinkets Updated 4.2.1+26.3, Java 25.
- Local diagnostic log and ZIP exporter are present.
- Borrowed-tool recovery helpers now include orphaned marker cleanup, active-loan validation, and belt-upgrade transfer of active/pending loan associations.
- Core gameplay, inventory, radial, and diagnostics source still materially trails Fabric 26.4.1.

## Remaining port work

- Bring core borrowed-tool lifecycle, inventory/container behavior, tier rules, recipes, and item interactions to the 26.4.1 standard.
- Port the current inventory pouch-slot behavior, input guards, and creative/recipe-book handling where supported by 26.3 APIs.
- Compare and port radial selection, deposit/swap behavior, ninth-slot behavior, close animation, and server-confirmed feedback.
- Bring diagnostics up to parity, including the live debug HUD and complete debug-screen controls.
- Audit updater artifact selection, checksum verification, staging, and launcher restart against the current reference.
- Audit all settings, keybinds, payloads, optional integrations, and resources.

## Verification

Actions run #1919 passed Fabric 26.3 compilation and packaging smoke tests. This is not runtime validation. In-game checks are still required for belt equip, pouch slots, radial interactions, borrowed-item return, persistence, tool automation, right-click priority, middle-click Pick Block, and updater behavior.
