package dev.utilitybelt;

import dev.utilitybelt.item.UtilityBeltItem;
import dev.utilitybelt.storage.BeltContents;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;

public final class UniversalUtilityBelt implements ModInitializer {
    public static final String MOD_ID = "universal_utility_belt";

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    public static final ResourceKey<Item> UTILITY_BELT_KEY =
            ResourceKey.create(Registries.ITEM, id("utility_belt"));

    public static final Item UTILITY_BELT = Registry.register(
            BuiltInRegistries.ITEM,
            UTILITY_BELT_KEY,
            new UtilityBeltItem(new Item.Properties()
                    .setId(UTILITY_BELT_KEY)
                    .stacksTo(1)
                    .component(BeltContents.COMPONENT, BeltContents.empty()))
    );

    @Override
    public void onInitialize() {
        BeltContents.register();
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> entries.accept(UTILITY_BELT));
    }
}
