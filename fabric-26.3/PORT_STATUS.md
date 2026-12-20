# Fabric 26.3 Port Status

This is the dedicated Fabric build target for Minecraft 26.3. Its gameplay, belt tiers, inventory behavior, radial/settings screens, recipes, models, textures, and diagnostic features are intended to match the working 26.4.1 baseline. Version-specific Minecraft and Fabric API adaptations are maintained here where the 26.3 client APIs differ.

## Build target

- Minecraft: 26.3
- Fabric Loader: 0.19.5
- Fabric API: 0.169.4+26.3
- Trinkets Updated: 4.2.1+26.3
- Mod Menu: 21.0.3 (optional integration)
- Java: 25

## Verification status

The 26.3 source port is under active compatibility validation. A successful compile/package job is required before calling the port build-verified; runtime checks are still required for belt equip/unequip, inventory and radial interactions, cursor deposits, borrowed-item return, persistence, tool automation, and right-click priority. CI success alone does not establish in-game behavior.
