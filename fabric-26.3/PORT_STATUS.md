# Fabric 26.3 Port Status

This is the dedicated Fabric build target for Minecraft 26.3. It carries the current Universal Utility Belt Fabric implementation, including the inventory and radial screens, settings, public Mod Menu configuration entrypoint, models, textures, recipes, tags, and language resources.

## Build target

- Minecraft: 26.3
- Fabric Loader: 0.19.5
- Fabric API: 0.169.4+26.3
- Trinkets Updated: 4.2.1+26.3
- Mod Menu: 21.0.3 (optional integration)
- Java: 25
- Fabric Loom: 1.17.21

## Verification

GitHub Actions builds this module independently and verifies that the output JAR contains `fabric.mod.json`. A successful build confirms compilation and packaging, not full runtime compatibility. Live in-game checks remain necessary for equipping the belt, inventory/radial interactions, borrowed-item return, persistence, tool automation, right-click priority, and multiplayer synchronization.
