package com.universalutilitybelt;

import com.universalutilitybelt.item.UtilityBeltItem;
import com.universalutilitybelt.inventory.BeltContainer;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.network.OpenBeltPayload;
import com.universalutilitybelt.network.DepositHeldItemPayload;
import com.universalutilitybelt.network.SelectBeltSlotPayload;
import com.universalutilitybelt.network.SwapInventoryToolPayload;
import com.universalutilitybelt.network.SwapHotbarToolPayload;
import com.universalutilitybelt.network.ToggleActiveBeltSlotPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.BucketItem;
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
    private record ActiveBeltSelection(ItemStack beltStack, int beltSlot, int hotbarSlot, ItemStack previousStack) {}
    private static final Map<UUID, ActiveBeltSelection> ACTIVE_BELT_SELECTIONS = new HashMap<>();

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

    private static void swapHotbarTool(ServerPlayer player, int hotbarSlot) {
        var inventory = player.getInventory();
        if (hotbarSlot < 0 || hotbarSlot >= 9) return;
        int selected = inventory.getSelectedSlot();
        if (hotbarSlot == selected) return;
        ItemStack selectedStack = inventory.getItem(selected);
        ItemStack toolStack = inventory.getItem(hotbarSlot);
        if (toolStack.isEmpty() || selectedStack.getItem() instanceof UtilityBeltItem) return;

        // Move the existing hotbar tool into the player's fixed working slot.
        // The displaced stack (often empty) goes back into the tool's old slot.
        inventory.setItem(selected, toolStack);
        inventory.setItem(hotbarSlot, selectedStack);
        inventory.setChanged();
        player.containerMenu.broadcastChanges();
    }

    private static boolean isBucketStack(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof BucketItem || stack.is(Items.MILK_BUCKET));
    }

    private static void depositHeldItem(ServerPlayer player) {
        ActiveBeltSelection active = ACTIVE_BELT_SELECTIONS.get(player.getUUID());
        if (active != null) {
            deactivateBeltItem(player, active);
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Tool returned to the belt."), true);
            return;
        }

        int selected = player.getInventory().getSelectedSlot();
        ItemStack held = player.getInventory().getItem(selected);
        if (held.isEmpty()) return;
        BeltLocation location = findBelt(player);
        if (location == null || location.stack().isEmpty()) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("No Utility Belt found."), true);
            return;
        }

        BeltInventory inventory = new BeltInventory(location.stack(), location.update());
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).isEmpty() && inventory.canPlaceItem(i, held)) {
                inventory.setItem(i, held.copy());
                player.getInventory().setItem(selected, ItemStack.EMPTY);
                player.getInventory().setChanged();
                player.containerMenu.broadcastChanges();
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Deposited into Utility Belt."), true);
                return;
            }
        }
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal("No available belt slot for that item."), true);
    }

    // Automatic mining selection keeps its original swap behavior; radial selection uses the active-slot path below.
    private static void selectBeltItem(ServerPlayer player, int slot) {
        if (slot < 0 || slot >= UtilityBeltItem.SLOT_COUNT) return;
        BeltLocation location = findBelt(player);
        if (location == null || location.stack().isEmpty()) return;
        BeltInventory inventory = new BeltInventory(location.stack(), location.update());
        ItemStack utility = inventory.getItem(slot);
        if (utility.isEmpty() || !inventory.canPlaceItem(slot, utility)) return;
        int selected = player.getInventory().getSelectedSlot();
        ItemStack held = player.getInventory().getItem(selected);
        if (isBucketStack(held)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Deposit your bucket with Ctrl+B before selecting another belt item."), true);
            return;
        }
        if (held.getItem() instanceof UtilityBeltItem) return;
        inventory.setItem(slot, held.copy());
        player.getInventory().setItem(selected, utility.copy());
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }
    private static void syncActiveItemToBelt(ActiveBeltSelection active, ServerPlayer player) {
        ItemStack activeStack = player.getInventory().getItem(active.hotbarSlot()).copy();
        BeltInventory beltInventory = new BeltInventory(active.beltStack());
        beltInventory.setItem(active.beltSlot(), activeStack);
    }

    private static void deactivateBeltItem(ServerPlayer player, ActiveBeltSelection active) {
        syncActiveItemToBelt(active, player);
        player.getInventory().setItem(active.hotbarSlot(), active.previousStack().copy());
        player.getInventory().setChanged();
        ACTIVE_BELT_SELECTIONS.remove(player.getUUID());
        player.containerMenu.broadcastChanges();
    }

    private static void toggleActiveBeltItem(ServerPlayer player, int slot) {
        if (slot < 0 || slot >= UtilityBeltItem.SLOT_COUNT) return;
        ActiveBeltSelection active = ACTIVE_BELT_SELECTIONS.get(player.getUUID());
        if (active != null && active.beltSlot() == slot) {
            deactivateBeltItem(player, active);
            return;
        }
        BeltLocation location = findBelt(player);
        if (location == null || location.stack().isEmpty()) return;
        BeltInventory beltInventory = new BeltInventory(location.stack(), location.update());
        ItemStack utility = beltInventory.getItem(slot);
        if (utility.isEmpty() || !beltInventory.canPlaceItem(slot, utility)) return;
        if (active != null && active.beltSlot() != slot && isBucketStack(utility)) {
            // Finish the previous non-bucket selection first. The bucket then
            // becomes a normal held item and is never tracked for auto-return.
            deactivateBeltItem(player, active);
            active = null;
            location = findBelt(player);
            if (location == null || location.stack().isEmpty()) return;
            beltInventory = new BeltInventory(location.stack(), location.update());
            utility = beltInventory.getItem(slot);
            if (utility.isEmpty()) return;
        }
        int selected = active == null ? player.getInventory().getSelectedSlot() : active.hotbarSlot();
        ItemStack held = player.getInventory().getItem(selected);
        if (active == null && isBucketStack(held) && !isBucketStack(utility)) {
            // A bucket stays in the hand after use, but choosing another radial item
            // is an explicit swap: store the bucket in the chosen item's belt slot
            // and bring the chosen item into the hand. Its contents are preserved.
            beltInventory.setItem(slot, held.copy());
            player.getInventory().setItem(selected, utility.copy());
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
            return;
        }
        if (active == null && isBucketStack(utility)) {
            if (!held.isEmpty() && !beltInventory.canPlaceItem(slot, held)) {
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Make room in your belt before equipping this bucket."), true);
                return;
            }
            // Buckets are deliberately not tracked as active belt items: the bucket
            // remains in the player's hand after filling/emptying. The displaced
            // held stack, if any, occupies the bucket's former belt slot.
            beltInventory.setItem(slot, held.copy());
            player.getInventory().setItem(selected, utility.copy());
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
            return;
        }
        ItemStack previous = active == null ? held.copy() : active.previousStack().copy();
        if (active != null) {
            // Persist the currently active tool to its original belt slot first.
            syncActiveItemToBelt(active, player);
            // The BeltInventory above was created before that write and contains
            // a stale snapshot of the belt contents. Rebuild it so removing the
            // next selected item cannot overwrite the tool we just returned.
            location = findBelt(player);
            if (location == null || location.stack().isEmpty()) return;
            beltInventory = new BeltInventory(location.stack(), location.update());
            utility = beltInventory.getItem(slot);
            if (utility.isEmpty()) return;
        }
        // Move the stack out of the belt while it is acting as the real held stack.
        // It is returned to this exact slot, with all use/durability changes, on deactivation.
        beltInventory.setItem(slot, ItemStack.EMPTY);
        player.getInventory().setItem(selected, utility.copy());
        player.getInventory().setChanged();
        ACTIVE_BELT_SELECTIONS.put(player.getUUID(), new ActiveBeltSelection(location.stack(), slot, selected, previous));
        player.containerMenu.broadcastChanges();
    }

    private static void clearActiveIfHotbarChanged(ServerPlayer player) {
        ActiveBeltSelection active = ACTIVE_BELT_SELECTIONS.get(player.getUUID());
        if (active != null && player.getInventory().getSelectedSlot() != active.hotbarSlot()) deactivateBeltItem(player, active);
    }

    @Override
    public void onInitialize() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(output -> output.accept(UTILITY_BELT));
        PayloadTypeRegistry.serverboundPlay().register(OpenBeltPayload.TYPE, OpenBeltPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(DepositHeldItemPayload.TYPE, DepositHeldItemPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SelectBeltSlotPayload.TYPE, SelectBeltSlotPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SwapInventoryToolPayload.TYPE, SwapInventoryToolPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SwapHotbarToolPayload.TYPE, SwapHotbarToolPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ToggleActiveBeltSlotPayload.TYPE, ToggleActiveBeltSlotPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(OpenBeltPayload.TYPE, (payload, context) ->
                context.server().execute(() -> openBelt(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(DepositHeldItemPayload.TYPE, (payload, context) ->
                context.server().execute(() -> depositHeldItem(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(SelectBeltSlotPayload.TYPE, (payload, context) ->
                context.server().execute(() -> selectBeltItem(context.player(), payload.slot())));
        ServerPlayNetworking.registerGlobalReceiver(SwapInventoryToolPayload.TYPE, (payload, context) ->
                context.server().execute(() -> swapInventoryTool(context.player(), payload.slot())));
        ServerPlayNetworking.registerGlobalReceiver(SwapHotbarToolPayload.TYPE, (payload, context) ->
                context.server().execute(() -> swapHotbarTool(context.player(), payload.slot())));
        ServerPlayNetworking.registerGlobalReceiver(ToggleActiveBeltSlotPayload.TYPE, (payload, context) ->
                context.server().execute(() -> toggleActiveBeltItem(context.player(), payload.slot())));

        ServerTickEvents.END_SERVER_TICK.register(server ->
                server.getPlayerList().getPlayers().forEach(UniversalUtilityBelt::clearActiveIfHotbarChanged));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                server.execute(() -> {
                    ServerPlayer player = handler.player;
                    ActiveBeltSelection active = ACTIVE_BELT_SELECTIONS.get(player.getUUID());
                    if (active != null) deactivateBeltItem(player, active);
                }));
        LOGGER.info("Universal Utility Belt initialized.");
    }
}
