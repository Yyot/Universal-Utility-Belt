# Universal Utility Belt

A Minecraft Java 26.4 Fabric mod that adds an equippable nine-slot utility belt, automatic tool selection, right-click tool actions, and a radial item selector.

## Requirements

- Minecraft Java **26.4**
- Java **25**
- Fabric Loader **0.20.1+**
- Fabric API **0.169.3+26.4**
- Trinkets Updated **4.3.1+26.4** (required)
- Cloth Config and Mod Menu are optional.

## Features

- **Equippable belt:** Uses the `legs/belt` Trinkets Updated slot. The belt can also be used while carried in the player's inventory.
- **Nine-slot storage:** Contents are stored in the belt ItemStack's vanilla container component and written back when inventory changes.
- **Belt inventory screen:** Press **B** to open the belt inventory. Press **G** to deposit the held item directly into the belt inventory.
- **Radial selector:** Press **R** to open the nine-position selector, featuring a centered gold **✦ UTILITY BELT ✦** header. Borrow an item into the selected hotbar slot. When holding a borrowed belt item, the radial center previews it; click any empty radial slot to return it to the belt slot it originally came from. Ordinary inventory items cannot be deposited through the radial selector.
- **Automatic tool selection:** When belt automation is enabled, the selected hotbar slot stays the fixed working slot. If it is empty, an ordinary tool from another hotbar slot is moved into it first. Matching belt tools replace the current item in that same slot, and borrowed tools return to their original belt slots. If the belt has no match, suitable tools from the player's hotbar or main inventory are swapped into the fixed working slot; automatic selection does not change to a different hotbar slot. Among suitable belt tools, it selects the fastest mining tool; tools within 5% of the fastest speed are treated as comparable, and the one with the most remaining durability is preferred.
- **Right-click belt tools:** Belt-stored hoes, shovels, axes, brushes, and shears can perform supported right-click actions without permanently moving them into the hand. Dirt can be configured for hoe or shovel behavior.
- **Spyglass support:** The belt can supply a spyglass while aiming into open air. Its delay is configurable; projectile throws receive an additional quiet period so repeated throws are not interrupted.
- **Power switch:** The settings screen includes a master power button. Turning it off pauses automatic tool selection, belt right-click tools, automatic spyglass activation, and per-slot Auto Return. This makes manual borrowing practical: borrowed items stay in the hotbar until manually returned or power is restored. Manual inventory/radial access remains available.
- **Per-slot Auto Return:** Configure whether each belt slot's borrowed item returns automatically.
- **Punchy compatibility:** Includes an optional compatibility adjustment for belt rendering when Punchy is installed.
- **Extensible item tags:** Datapack item tags control allowed and denied belt contents; vanilla utility tools are also accepted by built-in checks.

## Controls

| Key | Action |
|---|---|
| **B** | Open belt inventory |
| **G** | Deposit held item into belt inventory |
| **R** | Open radial selector |
| **H** | Toggle belt power |
| **V** | Recover cached/borrowed items |
| **K** | Open belt settings |

All key bindings, including **Deposit Held Item**, can be changed in Minecraft's Controls menu.

## Configuration

The settings screen provides:
- Master belt power (also toggled with **H**).
- Right-click tool use.
- Spyglass activation.
- Dirt right-click behavior (hoe or shovel).
- Spyglass delay.
- Auto Return per belt slot.

Client settings are saved in `config/universalutilitybelt.properties`.

### Third-party config screen API

Universal Utility Belt exposes a small client API for mod managers and other integrations. It uses a dedicated Fabric entrypoint and does not add another settings UI or require Mod Menu.

- Entrypoint key: `universalutilitybelt:config`
- API type: `com.universalutilitybelt.api.client.BeltConfigScreenProvider`
- API version: `BeltConfigScreenProvider.API_VERSION` (currently `1`)

A compatible manager can compile against the API and discover the provider at runtime:

```java
if (FabricLoader.getInstance().isModLoaded("universalutilitybelt")) {
    List<BeltConfigScreenProvider> providers = FabricLoader.getInstance()
            .getEntrypoints(BeltConfigScreenProvider.ENTRYPOINT, BeltConfigScreenProvider.class);

    if (!providers.isEmpty()) {
        Screen configScreen = providers.get(0).createConfigScreen(parent);
        // Open configScreen using the manager's normal screen-navigation flow.
    }
}
```

The API is client-only in use. Managers should treat Universal Utility Belt as an optional integration, check that it is installed before requesting the entrypoint, and avoid making it a hard dependency. The returned screen is the same finalized settings screen used by the in-game keybind and Mod Menu. This is an integration contract for managers that choose to support it; it does not make unrelated managers automatically discover every mod's settings.

## Build

The GitHub Actions workflow builds the project with Java 25 and Gradle 9.9.4 and uploads the resulting JAR as an artifact. For a local build, run:

```bash
./gradlew build
```

## Testing notes

The project has been built successfully in GitHub Actions, but a successful build is not a substitute for in-game verification. Please test item return/persistence, bucket and map transformations, right-click priority, death/disconnect recovery, multiplayer synchronization, and model alignment with the resource packs and player-model mods you use.

Modded tools depend on their item/block tags or Minecraft's correct-tool behavior.

Automatic tool priority ranks suitable belt tools by effective mining speed, including the vanilla Efficiency bonus, then uses remaining durability as a tie-breaker for tools within 5% of the fastest speed. A suitable tool already in hand is kept unless a belt tool is meaningfully faster.

After a crop is targeted, automatic tool switching is suppressed for a brief 12-tick harvest grace period, regardless of the block the crosshair lands on next. Releasing attack clears the protection.

- Brush detection targets Minecraft's actual brushable block type, so suspicious sand and suspicious gravel can trigger a belt-stored brush.
