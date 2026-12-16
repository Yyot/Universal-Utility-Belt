# Universal Utility Belt (Minecraft Java 26.4 / Fabric)

This project targets Minecraft 26.4, Fabric Loader 0.20.1, Fabric API 0.169.3+26.4, Java 25, Loom 1.19, and Gradle 9.8. Trinkets Updated 4.3.1+26.4 is required. This project enables the existing `legs/belt` slot for players through `data/trinkets/entities/universalutilitybelt.json` and adds the Utility Belt item to `data/trinkets/tags/item/legs/belt.json`.

## Current implementation
- Shaped recipe: 3 leather + 1 iron ingot (`LIL` / ` L `).
- Nine-slot inventory stored in the belt stack's vanilla container component.
- Inventory changes write back to the owning belt stack as they happen.
- Belt inventory key (B) opens the server-side menu when the belt is equipped in `legs/belt` or is in the player's inventory/offhand. Equip it by dragging it into the `legs/belt` slot in the Trinkets inventory.
- Radial selector key (R) opens a 9-position radial utility selector with item icons; clicking swaps the selected item into the main hand server-side. This means spyglass, fishing rod, buckets, brush, and flint-and-steel use their normal vanilla behavior once selected.
- Mode key (G) cycles Automatic / Manual / Passive; toggle key (H) enables/disables belt automation. Automatic mode checks the targeted block and requests a matching tool from the belt.
- Deny tag blocks combat items; allow tag supports additional utility and modded tools.

## Build on GitHub
Upload the contents of this folder to a GitHub repository. The workflow in `.github/workflows/build.yml` runs Gradle 9.8 with Java 25 and uploads the resulting JAR as an Actions artifact.

## Known limitations requiring in-game verification
- The item model now contains 3D wraparound belt geometry and is placed by Trinkets Updated's resource-pack rendering system. Exact alignment can still vary with player model/skin mods and needs in-game testing.
- The client and server now query TrinketsApi for the equipped belt as well as scanning inventory/offhand.
- Automatic mode and radial selection need multiplayer/in-game testing; no successful 26.4 build has been verified in this environment.
- Modded tools work automatically when their item/block tags or `isCorrectToolForDrops` behavior are compatible.
