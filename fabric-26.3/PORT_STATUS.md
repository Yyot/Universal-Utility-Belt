# Fabric 26.3 Port Status

This is the dedicated Fabric build target for Minecraft 26.3. It carries the finalized Fabric implementation, settings, inventory/radial UI, models, textures, recipes, tags, and language resources from the 26.4.1 module. The UI and gameplay implementation are intentionally kept in parity; this module changes only the version-specific build and dependency metadata.

## Build target

- Minecraft: 26.3
- Fabric Loader: 0.19.5
- Fabric API: 0.169.4+26.3
- Trinkets Updated: 4.2.1+26.3
- Mod Menu: 21.0.3 (optional integration)
- Java: 25

## Verification

GitHub Actions builds this module independently and verifies that the output JAR contains `fabric.mod.json`. Live in-game checks remain necessary for equipping the belt, inventory/radial interactions, borrowed-item return, persistence, tool automation, right-click priority, and multiplayer synchronization.
