package com.universalutilitybelt;

import com.universalutilitybelt.item.UtilityBeltItem;
import com.universalutilitybelt.inventory.BeltContainer;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.network.OpenBeltPayload;
import com.universalutilitybelt.network.SelectBeltSlotPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import dev.emi.trinkets.api.TrinketsApi;
import dev.emi.trinkets.api.TrinketInventory;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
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

    public static final Item UTILITY_BELT = Registry.register(
            BuiltInRegistries.ITEM,
            Identifier.fromNamespaceAndPath(MOD_ID, "utility_belt"),
            new UtilityBeltItem(new Item.Properties().stacksTo(1))
    );

    public static final MenuType<BeltContainer> BELT_MENU = Registry.register(
            BuiltInRegistries.MENU,
            Identifier.fromNamespaceAndPath(MOD_ID, "belt_menu"),
            new MenuType<>(BeltContainer::new, FeatureFlags.VANILLA_SET)
    );

    private record BeltLocation(ItemStack stack, Runnable update) {}

    private static BeltLocation findBelt(ServerPlayer player) {
        BeltLocation equipped = TrinketsApi.getTrinketComponent(player).map(component -> {
            var groups = component.getInventory();
            var legs = groups.get("legs");
            if (legs == null) return null;
            TrinketInventory beltSlot = legs.get("belt");
            if (beltSlot == null || beltSlot.size() == 0) return null;
            ItemStack stack = beltSlot.getItem(0);
            return stack.getItem() instanceof UtilityBeltItem ? new BeltLocation(stack, component::update) : null;
        }).orElse(null);
        if (equipped != null) return equipped;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.getItem() instanceof UtilityBeltItem) return new BeltLocation(stack, player.getInventory()::setChanged);
        }
        for (ItemStack stack : player.getInventory().offhand) {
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
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> entries.accept(UTILITY_BELT));
        PayloadTypeRegistry.playC2S().register(OpenBeltPayload.TYPE, OpenBeltPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(SelectBeltSlotPayload.TYPE, SelectBeltSlotPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(OpenBeltPayload.TYPE, (payload, context) ->
                context.server().execute(() -> openBelt(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(SelectBeltSlotPayload.TYPE, (payload, context) ->
                context.server().execute(() -> selectBeltItem(context.player(), payload.slot())));
        LOGGER.info("Universal Utility Belt initialized.");
    }
}
