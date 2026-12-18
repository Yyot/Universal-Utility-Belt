# Fabric 26.4.1 Port Status

This module is the dedicated Fabric build target for Minecraft 26.4.1. It carries the same current Fabric implementation, screens, settings, models, textures, recipes, tags, and language resources as the repository-root Fabric 26.4 module.

## Build target

- Minecraft: 26.4.1
- Fabric Loader: 0.20.1
- Fabric API: 0.169.5+26.4.1
- Trinkets Updated: 4.3.1+26.4
- Mod Menu: 22.0.0-rc.1 (optional integration)
- Java: 25

Trinkets Updated currently publishes its 4.3.1 release for 26.4 rather than a separately labeled 26.4.1 build. Its API is used unchanged here; successful compilation does not replace runtime compatibility testing on 26.4.1.

## Verification

GitHub Actions builds this module independently and verifies that the output JAR contains `fabric.mod.json`. Live in-game checks remain necessary for equipping the belt, inventory/radial interactions, borrowed-item return, persistence, tool automation, right-click priority, and multiplayer synchronization.
