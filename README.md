# Universal Utility Belt

> **ALPHA — EARLY DEVELOPMENT**

**Universal Utility Belt is an unfinished alpha project, not a stable release.** Features may be incomplete or change without notice; bugs, compatibility issues, and breaking changes are expected. Back up worlds before testing and include the Minecraft version, loader, logs, and reproduction steps when reporting an issue.

An equipment-based utility system for Minecraft Java 26.3, 26.4 and 26.4.1 on Fabric and NeoForge. Wear a tiered belt with up to nine utility slots, keep useful tools and items close at hand, and use automatic tool selection, borrowing, and supported right-click actions while preserving native Minecraft interactions.


## Features

### Belt and inventory

- **Wearable belt:** Equip the Utility Belt in the Trinkets Updated `legs/belt` slot. The belt also works while carried in your inventory.
- **Tiered utility slots:** Store tools and other supported utility items in the belt. Capacity depends on the tier (see below).
- **Mending:** Damaged Mending tools in the equipped belt can be repaired by collected XP, alongside worn and held gear. A belt that is only carried in the inventory is not included.
- **Dedicated inventory screen:** Open the belt inventory to manage its contents. 
- **Item persistence:** Belt contents and belt identity are stored with the belt ItemStack, so the inventory travels with the belt.
- **Contents-preserving upgrades:** Upgrade a belt even when it contains items. The upgrade carries its pouch contents and belt identity forward; you do not need to empty the belt first.
- **Deposit held item:** Move the item in your main hand directly into the belt inventory with a keybind.
- **Crafting recipe:** The recipe places leather on the left and right of an iron ingot in the top row, with one leather centered in the bottom row.

### Radial selector and borrowing

- **Nine-position radial menu:** Open the radial selector to choose an item from the belt and borrow it into your selected hotbar slot.
- **Borrowed-item tracking:** Borrowed items are tracked so the mod can return them to their original belt slots and restore the displaced hotbar item.
- **Radial deposit and return:** While holding an ordinary supported item, click an empty radial slot to deposit it there. Borrowed belt items still return through their loan record to the original belt slot, restoring the displaced hotbar item.
- **Per-slot Auto Return:** Each belt slot can independently enable or disable automatic return for manually borrowed tools. ON returns a tool when you switch away; OFF leaves it in the hotbar slot you borrowed it into until you return it.
- **Recovery handling:** A recovery keybind is available for cached or borrowed items. Borrowed-selection state is saved with player data so outstanding returns can be recovered across reconnects and player lifecycle transitions.

### Automatic tool selection

When automation is enabled, holding the attack control while targeting a block lets the belt select an appropriate tool.

- Supports axes, pickaxes, shovels, hoes, and shears for their matching block categories.
- Uses one working hotbar slot for automatic mining-tool selection. By default this is the currently selected slot; the optional **Permanent Tool** setting lets you choose a fixed hotbar slot. Manual borrowing uses your selected hotbar slot and follows per-slot Auto Return.
- If the working slot is empty, a suitable ordinary hotbar tool can be moved into it. If needed, a suitable tool from the main inventory can be swapped into the working slot.
- Matching belt tools are borrowed into the working slot. When the tool changes or is returned, the borrowed item goes back to its original belt slot and the displaced stack is restored.
- The belt ranks suitable tools by effective mining speed, including the vanilla Efficiency bonus. Tools within 5% of the fastest option are treated as comparable, with remaining durability used as the tie-breaker.
- A suitable tool already in hand is kept unless a belt tool is meaningfully faster.
- Crop targeting has a short harvest grace period to prevent an immediate tool swap after a crop breaks. The optional **Protect Growing Crops** setting can also prevent accidental breaking of immature crops while attacking.

### Right-click tool actions

With **Right-Click Tool Use** enabled, supported tools stored in the belt can be used without manually moving them into your hand first.

- **Axes:** Supported axe actions on logs and other axe-mineable blocks.
- **Hoes and shovels:** Supported dirt interactions. Choose whether dirt interactions use a hoe or shovel in the settings.
- **Brushes:** Brush suspicious sand and suspicious gravel using a belt-stored brush.
- **Shears:** Shear sheep, mooshrooms, and snow golems using shears stored in the belt.
- **Native interaction priority:** Normal held-item actions take priority, including eating, drinking, shields, bows/crossbows, projectiles, buckets, and valid block placement. Holding a matching tool also leaves its normal vanilla interaction intact.

### Spyglass

- The belt can automatically supply a stored spyglass while you aim into open air.
- Configure the hold delay in the settings screen.
- A quiet period after projectile throws helps prevent repeated throws from being interrupted by spyglass activation.

### Master power switch

The belt's master automation setting can be toggled in the settings screen or with its keybind.

When power is OFF, automatic tool selection, belt right-click tool use, automatic spyglass activation, and automatic return behavior are paused. Manual belt inventory and radial access remain available, so you can still manage the belt and borrow items yourself. Manually borrowed items are not automatically returned while power is off.

## Belt tiers

| Belt | Slots | Made from |
|---|---|---|
| Worn | 2 | Base recipe |
| Reinforced | 3 | Worn belt and 4 copper ingots |
| Advanced | 4 | Reinforced belt and 3 iron ingots |
| Expert | 5 | Advanced belt and 3 gold ingots |
| Masterwork | 7 | Expert belt and 3 diamonds |
| Specialist | 9 | Smithing: Masterwork belt, netherite upgrade template and netherite ingot |

## Controls

The defaults below can all be changed in Minecraft's **Options → Controls → Key Binds** menu.

| Default key | Action |
|---|---|
| **B** | Open belt inventory |
| **G** | Deposit held item into the belt |
| **R** | Open radial selector |
| **H** | Toggle belt automation power |
| **V** | Recover cached/borrowed items |
| **K** | Open belt settings |
| **F7** | Toggle visual inventory-screen tracing |
| **F8** | Open/close the belt debug screen |

The mod registers its own **Universal Utility Belt** keybind category.

## Settings

Open the settings screen with **K**, or use the **Configure** entry provided by Mod Menu on Fabric.

| Setting | What it does |
|---|---|
| **Power** | Master switch for automatic belt behavior |
| **Right-Click Tool Use** | Enables supported belt-stored tool actions |
| **Spyglass** | Enables automatic spyglass activation |
| **Dirt Tool** | Chooses hoe or shovel behavior for dirt interactions |
| **Spyglass Hold Delay** | Sets the delay before the belt supplies a spyglass |
| **Permanent Tool** | When enabled, automatic mining-tool selection uses a fixed hotbar slot. Manual borrowing still uses the currently selected hotbar slot |
| **Hotbar Slot** | Selects the fixed working slot when Permanent Tool is enabled |
| **Protect Growing Crops** | Prevents accidental breaking of immature crops while attacking |
| **Auto Return (per slot)** | ON returns a manually borrowed tool when you switch away; OFF leaves it in the hotbar until you return it. Automatic return is also paused when master Power is OFF |

Enabled options are highlighted in the settings UI. Client settings are saved to:

```
config/universalutilitybelt.properties
```

### Combat Settings

The **Combat Settings** button in belt settings controls protection against unwanted automatic tool switching during fights.

| Setting | Default | What it does |
|---|---|---|
| **Combat Protection** | On | Master switch for the options below |
| **Nearby Mob Check** | On | With a weapon out, blocks switching while a hostile mob is visible and in range |
| **Sneak Override** | On | Sneak while mining to switch anyway |
| **Hold Delay** | 0.30 s | How long to mine with a weapon out before switching |
| **Combat Lock** | 3.00 s | How long protection lasts after a hit; holding on a block can end it early |
| **Mob Radius** | 6 blocks | Range for the Nearby Mob Check |

These are saved separately, to `config/universalutilitybelt-combat.properties`.

## Item compatibility and datapack tags

The belt uses item tags to define which items are accepted and which are explicitly denied. The built-in allowed tag includes vanilla utility tools and items such as spyglasses, fishing rods, flint and steel, brushes, buckets, leads, compasses, clocks, torches, pearls, eyes, flint, fire charges, and maps.

Vanilla swords, bows, crossbows, tridents, shields, and totems are listed in the denied tag. The denied list takes precedence over the allowed list. Vanilla utility tools are also recognized by built-in checks.

Datapacks can extend or adjust these tags:

- `universalutilitybelt:allowed`
- `universalutilitybelt:denied`

Modded tool behavior depends on the relevant item/block tags or Minecraft's correct-tool behavior. A modded item being accepted into the belt does not automatically guarantee that every mod-specific interaction is supported.

## Mod manager integration

Universal Utility Belt includes a small client-side API for mod managers and other integrations to open the existing settings screen. Mod Menu uses this same provider rather than maintaining a separate configuration screen.

- **Fabric entrypoint:** `universalutilitybelt:config`
- **API interface:** `com.universalutilitybelt.api.client.BeltConfigScreenProvider`
- **API version:** `BeltConfigScreenProvider.API_VERSION` (currently `1`)

A compatible Fabric integration can discover the provider at runtime:

```java
if (FabricLoader.getInstance().isModLoaded("universalutilitybelt")) {
    List<BeltConfigScreenProvider> providers = FabricLoader.getInstance()
            .getEntrypoints(
                    BeltConfigScreenProvider.ENTRYPOINT,
                    BeltConfigScreenProvider.class
            );

    if (!providers.isEmpty()) {
        Screen configScreen = providers.get(0).createConfigScreen(parent);
        // Open configScreen using the manager's normal screen-navigation flow.
    }
}
```

The API is client-side and optional. Integrations should check that the mod is installed before requesting the entrypoint and should not make Universal Utility Belt a hard dependency. The API gives compatible managers a supported way to open this mod's settings; it does not make unrelated mod managers automatically discover every mod's configuration.

## Supported versions and requirements

All six target builds require **Java 25**. Use the JAR that matches both your Minecraft version and mod loader; Fabric and NeoForge files are not interchangeable.

| Minecraft | Loader | Project module | Notes |
|---|---|---|---|
| **26.3** | Fabric 0.19.5+ | `fabric-26.3/` | Fabric API 0.169.4+26.3; Trinkets Updated 4.2.1+26.3 (required); Mod Menu 21.0.3 (optional) |
| **26.3** | NeoForge 26.3.0.119 | `neoforge-26.3/` | Dedicated compatibility module; requires Trinkets Updated 4.2.1+26.3 |
| **26.4** | Fabric 0.20.1+ | `fabric-26.4/` | Fabric API 0.169.3+26.4; Trinkets Updated 4.3.1+26.4 (optional; wearable slot) |
| **26.4.1** | Fabric 0.20.1+ | `fabric-26.4.1/` | Fabric API 0.169.5+26.4.1; Trinkets Updated 4.3.1+26.4 (optional; wearable slot) |
| **26.4** | NeoForge 26.4.0.34-beta | `neoforge-26.4/` | Trinkets Updated 4.3.1+26.4 (optional; accessory slot) |
| **26.4.1** | NeoForge 26.4.1.0-beta | `neoforge-26.4.1/` | Trinkets Updated 4.3.1+26.4 (optional; accessory slot) (optional; wearable slot) |

Mod Menu is an optional configuration integration for Fabric. Trinkets Updated provides the wearable/accessory slot: it is required on the 26.3 targets and optional on 26.4/26.4.1, where the belt still works from the inventory without it. NeoForge 26.4 and 26.4.1 target the corresponding NeoForge beta loader lines shown above.

## Build

The project uses Gradle **9.9.4** and Java **25**. Each loader/version target is an independent Gradle project in its own module directory. Run commands from the repository root and use `-p` to select the target module.

**Build Fabric for Minecraft 26.3**

Windows:
```powershell
.\gradlew.bat --no-daemon -p fabric-26.3 clean build
```

macOS / Linux:
```bash
./gradlew --no-daemon -p fabric-26.3 clean build
```

The Fabric 26.3 runtime JAR is written to `fabric-26.3/build/libs/`.

**Build Fabric 26.4**

Windows:
```powershell
.\gradlew.bat --no-daemon -p fabric-26.4 clean build
```

macOS / Linux:
```bash
./gradlew -p fabric-26.4 clean build
```

Each Minecraft/loader target now lives in its own module directory. Use the matching module with `-p`, such as `-p fabric-26.4.1` or `-p neoforge-26.3`.

GitHub Actions builds each of the six targets independently with Java 25 and publishes each JAR as a separate workflow artifact. These are CI artifacts, not necessarily stable or published release files.

## Testing and support notes

GitHub Actions builds and runs packaging smoke checks for every Fabric and NeoForge target. The checks validate the produced JAR and selected metadata/resources; they are not a substitute for launching Minecraft and testing gameplay. A green workflow does not prove that every feature works correctly in-game.

A successful Gradle or GitHub Actions build confirms compilation and packaging; it does not by itself confirm every interaction in a live game. In-game verification should cover filled-belt tier upgrades, item persistence, borrowing and return behavior, bucket/map transformations, right-click priority, inventory-full handling, death/reconnect recovery, multiplayer synchronization, and model alignment with different player models, animations, and resource packs.

Known compatibility boundaries:

- Modded tool matching relies on compatible item/block tags or Minecraft's correct-tool behavior.
- Player model, animation, and resource-pack combinations can affect the visual alignment of the worn belt.
- The public config-screen API is a Fabric integration point; third-party managers must explicitly support it.
