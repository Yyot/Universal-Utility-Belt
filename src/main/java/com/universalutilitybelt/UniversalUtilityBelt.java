package com.universalutilitybelt;

import com.universalutilitybelt.item.UtilityBeltItem;
import com.universalutilitybelt.inventory.BeltContainer;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.network.OpenBeltPayload;
import com.universalutilitybelt.network.SelectBeltSlotPayload;
import com.universalutilitybelt.network.SwapInventoryToolPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import eu.pb4.trinkets.api.TrinketsApi;
import eu.pb4.trinkets.api.TrinketInventory;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class UniversalUtilityBelt implements ModInitializer {
    public static final String MOD_ID = "universalutilitybelt";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final Identifier UTILITY_BELT_ID =
            Identifier.fromNamespaceAndPath(MOD_ID, "utility_belt");

    public static final Item UTILITY_BELT = Registry.register(
            BuiltInRegistries.ITEM,
            UTILITY_BELT_ID,
            new UtilityBeltItem(new Item.Properties()
                    .setId(ResourceKey.create(Registries.ITEM, UTILITY_BELT_ID))
                    .stacksTo(1))
    );

    public static final MenuType<BeltContainer> BELT_MENU = Registry.register(
            BuiltInRegistries.MENU,
            Identifier.fromNamespaceAndPath(MOD_ID, "belt_menu"),
            new MenuType<>(BeltContainer::new, FeatureFlags.VANILLA_SET)
    );

    private record BeltLocation(ItemStack stack, Runnable update) {}

    private static BeltLocation findBelt(ServerPlayer player) {
        var attachment = TrinketsApi.getAttachment(player);
        if (attachment != null) {
            var groups = attachment.getInventory();
            var legs = groups.get("legs");
            if (legs != null) {
                TrinketInventory beltSlot = legs.get("belt");
                if (beltSlot != null && beltSlot.getContainerSize() > 0) {
                    ItemStack stack = beltSlot.getItem(0);
                    if (stack.getItem() instanceof UtilityBeltItem) {
                        // BeltInventory writes its container component directly to this stack.
                        return new BeltLocation(stack, () -> {});
                    }
                }
            }
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof UtilityBeltItem) return new BeltLocation(stack, player.getInventory()::setChanged);
        }
        return null;
    }

    private static void openBelt(ServerPlayer player) {
        BeltLocation location = findBelt(player);
        if (location == null || location.stack().isEmpty()) return;
        BeltInventory inventory = new BeltInventory(location.stack(), location.update());
        player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                (syncId, playerInventory, p) -> new BeltContainer(syncId, playerInventory, inventory),
                net.minecraft.network.chat.Component.translatable("container.universalutilitybelt.belt")));
    }

    private static void swapInventoryTool(ServerPlayer player, int inventorySlot) {
        var inventory = player.getInventory();
        if (inventorySlot < 9 || inventorySlot >= inventory.getContainerSize()) return;
        int selected = inventory.getSelectedSlot();
        ItemStack selectedStack = inventory.getItem(selected);
        ItemStack inventoryStack = inventory.getItem(inventorySlot);
        if (inventoryStack.isEmpty() || selectedStack.getItem() instanceof UtilityBeltItem) return;

        inventory.setItem(selected, inventoryStack);
        inventory.setItem(inventorySlot, selectedStack);
        inventory.setChanged();
        player.containerMenu.broadcastChanges();
    }

    private static void selectBeltItem(ServerPlayer player, int slot) {
        if (slot < 0 || slot >= UtilityBeltItem.SLOT_COUNT) return;
        BeltLocation location = findBelt(player);
        if (location == null || location.stack().isEmpty()) return;
        BeltInventory inventory = new BeltInventory(location.stack(), location.update());
        ItemStack utility = inventory.getItem(slot);
        if (utility.isEmpty() || !inventory.canPlaceItem(slot, utility)) return;
        int selected = player.getInventory().getSelectedSlot();
        ItemStack held = player.getInventory().getItem(selected);
        if (held.getItem() instanceof UtilityBeltItem) return;
        inventory.setItem(slot, held.copy());
        player.getInventory().setItem(selected, utility.copy());
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }

    @Override
    public void onInitialize() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(output -> output.accept(UTILITY_BELT));
        PayloadTypeRegistry.serverboundPlay().register(OpenBeltPayload.TYPE, OpenBeltPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SelectBeltSlotPayload.TYPE, SelectBeltSlotPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(OpenBeltPayload.TYPE, (payload, context) ->
                context.server().execute(() -> openBelt(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(SelectBeltSlotPayload.TYPE, (payload, context) ->
                context.server().execute(() -> selectBeltItem(context.player(), payload.slot())));
        ServerPlayNetworking.registerGlobalReceiver(SwapInventoryToolPayload.TYPE, (payload, context) ->
                context.server().execute(() -> swapInventoryTool(context.player(), payload.slot())));
        LOGGER.info("Universal Utility Belt initialized.");
    }
}
