# Universal Utility Belt — project foundation

Target: Minecraft Java 26.4, Fabric, Java 25.

## Included in this foundation

- Fabric 26.4 project configuration.
- Registered, single-stack Universal Utility Belt item.
- Creative inventory entry.
- Shaped crafting recipe: 3 leather + 1 iron ingot.
- Trinkets Updated 4.3.1+26.4 integration.
- Player `legs/belt` slot declaration.
- Initial player attachment render definition.

The belt slot is the official Trinkets Updated `legs/belt` slot. Traveler's Backpack uses the separate `chest/back` slot, so both are designed to coexist without editing either mod.

## Not implemented yet

This is not a finished playable mod. These features still need implementation:

- Persistent nine-slot belt inventory and GUI.
- Right-click interaction to open the GUI.
- Utility-only item filtering.
- Automatic context-aware tool selection.
- Manual radial selector and activation of utility items.
- Automatic / Manual / Passive modes and enable toggle.
- Full multiplayer synchronization and edge-case handling.
- Final custom 3D belt model and in-game positioning adjustments.

## Build requirements

- Java 25
- Gradle 9.8
- Fabric Loom 1.19
- Fabric Loader 0.20.1
- Fabric API 0.169.3+26.4
- Trinkets Updated 4.3.1+26.4

Open this folder as a Gradle project in IntelliJ IDEA. Run the Gradle `build` task.
The output jar will be in `build/libs/`.

## Testing warning

This project has not been compiled or launched in Minecraft in this environment. Do not use it
in an important survival world yet. Test in a disposable world and keep backups.
