package com.universalutilitybelt;

import static com.universalutilitybelt.BorrowedToolState.*;

import com.universalutilitybelt.item.UtilityBeltItem;
import com.universalutilitybelt.compat.AccessoryCompat;
import com.universalutilitybelt.inventory.BeltContainer;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.network.OpenBeltPayload;
import com.universalutilitybelt.network.DepositHeldItemPayload;
import com.universalutilitybelt.network.DepositCursorItemPayload;
import com.universalutilitybelt.network.DepositToBeltSlotPayload;
import com.universalutilitybelt.network.SelectBeltSlotPayload;
import com.universalutilitybelt.network.SwapInventoryToolPayload;
import com.universalutilitybelt.network.SwapHotbarToolPayload;
import com.universalutilitybelt.network.ToggleActiveBeltSlotPayload;
import com.universalutilitybelt.network.RecoverCachedItemPayload;
import com.universalutilitybelt.network.SetAutoReturnPayload;
import com.universalutilitybelt.network.SetUseOptionsPayload;
import com.universalutilitybelt.network.SetPermanentToolSlotPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.tags.ItemTags;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.entity.item.ItemEntity;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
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
import net.minecraft.world.item.Rarity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class UniversalUtilityBelt implements ModInitializer {
    public static final String MOD_ID = "universalutilitybelt";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final Identifier UTILITY_BELT_ID =
            Identifier.fromNamespaceAndPath(MOD_ID, "worn_utility_belt");

    public static final Item UTILITY_BELT = Registry.register(
            BuiltInRegistries.ITEM,
            UTILITY_BELT_ID,
            new UtilityBeltItem(new Item.Properties()
                    .setId(ResourceKey.create(Registries.ITEM, UTILITY_BELT_ID))
                    .stacksTo(1)
                    .rarity(Rarity.EPIC), 2)
    );

    /**
     * Kept registered so worlds created before the item was renamed retain
     * their existing belt stacks and container data.
     */
    private static final Identifier LEGACY_UTILITY_BELT_ID =
            Identifier.fromNamespaceAndPath(MOD_ID, "utility_belt");
    public static final Item LEGACY_UTILITY_BELT = Registry.register(
            BuiltInRegistries.ITEM,
            LEGACY_UTILITY_BELT_ID,
            new UtilityBeltItem(new Item.Properties()
                    .setId(ResourceKey.create(Registries.ITEM, LEGACY_UTILITY_BELT_ID))
                    .stacksTo(1)
                    .rarity(Rarity.EPIC), 2)
    );

    public static final Item REINFORCED_COPPER_BELT = registerTierBelt("reinforced_utility_belt", 3, false);
    public static final Item ADVANCED_IRON_BELT = registerTierBelt("advanced_utility_belt", 4, false);
    public static final Item EXPERT_GOLD_BELT = registerTierBelt("expert_utility_belt", 5, false);
    public static final Item MASTERWORK_DIAMOND_BELT = registerTierBelt("masterwork_utility_belt", 7, false);
    public static final Item NETHERITE_BELT = registerTierBelt("specialist_utility_belt", 9, true);
    private static Item registerTierBelt(String path, int slots, boolean fireResistant) {
        Identifier id = Identifier.fromNamespaceAndPath(MOD_ID, path);
        Item.Properties properties = new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(1).rarity(Rarity.EPIC);
        if (fireResistant) properties.fireResistant();
        return Registry.register(BuiltInRegistries.ITEM, id, new UtilityBeltItem(properties, slots));
    }

    public static final MenuType<BeltContainer> BELT_MENU = Registry.register(
            BuiltInRegistries.MENU,
            Identifier.fromNamespaceAndPath(MOD_ID, "belt_menu"),
            new MenuType<>(BeltContainer::new, FeatureFlags.VANILLA_SET)
    );

    // Borrowed-tool records and per-player state live in BorrowedToolState.\n\n    /** Call after every change to the player's active selections. */
    private static void saveSelections(ServerPlayer player) {
        Map<Integer, ActiveBeltSelection> active = ACTIVE_BELT_SELECTIONS.getOrDefault(player.getUUID(), Map.of());
        Map<String, ActiveBeltSelection> pending = PENDING_BORROWED_RETURNS.getOrDefault(player.getUUID(), Map.of());
        if (active.isEmpty() && pending.isEmpty()) {
            player.removeAttached(SAVED_SELECTIONS);
            return;
        }
        List<SavedSelection> saved = new java.util.ArrayList<>();
        active.values().forEach(a -> saved.add(new SavedSelection(a.beltSlot(), a.hotbarSlot(), a.borrowedItem(), a.previousStack().copy(), a.automaticToolSelection(), a.trackingId(), beltIdentity(a.beltStack()), false)));
        pending.values().forEach(a -> saved.add(new SavedSelection(a.beltSlot(), a.hotbarSlot(), a.borrowedItem(), a.previousStack().copy(), a.automaticToolSelection(), a.trackingId(), beltIdentity(a.beltStack()), true)));
        player.setAttached(SAVED_SELECTIONS, List.copyOf(saved));
    }

    /** Rebuild an identity-only belt reference after reconnect; never snapshot stale belt contents. */
    private static ItemStack beltIdentityReference(String identity) {
        if (identity == null || identity.isEmpty()) return ItemStack.EMPTY;
        ItemStack reference = new ItemStack(UTILITY_BELT);
        CustomData.update(DataComponents.CUSTOM_DATA, reference,
                tag -> tag.putString("universalutilitybelt_belt_id", identity));
        return reference;
    }

    /** Return anything that was still borrowed when the player's data was last saved. */
    private static void restoreSelections(ServerPlayer player) {
        List<SavedSelection> saved = player.getAttached(SAVED_SELECTIONS);
        if (saved == null || saved.isEmpty()) return;
        for (SavedSelection savedSelection : saved) {
            ActiveBeltSelection selection = new ActiveBeltSelection(beltIdentityReference(savedSelection.beltIdentity()), savedSelection.beltSlot(), savedSelection.hotbarSlot(),
                    savedSelection.borrowedItem(), savedSelection.previousStack().copy(), savedSelection.automaticToolSelection(), savedSelection.trackingId());
            if (savedSelection.pending()) {
                PENDING_BORROWED_RETURNS.computeIfAbsent(player.getUUID(), id -> new HashMap<>()).put(selection.trackingId(), selection);
            } else {
                activeSelections(player).put(selection.hotbarSlot(), selection);
            }
        }
        returnAllBorrowed(player);
    }

    private static boolean autoReturnEnabled(ServerPlayer player, int beltSlot) {
        // Master power OFF is a manual mode: borrowed items stay in the hotbar
        // until the player explicitly returns them or re-enables belt automation.
        return BELT_POWER_SETTINGS.getOrDefault(player.getUUID(), true)
                && AUTO_RETURN_SETTINGS.getOrDefault(player.getUUID(), Map.of()).getOrDefault(beltSlot, true);
    }

    private static Map<Integer, ActiveBeltSelection> activeSelections(ServerPlayer player) {
        return ACTIVE_BELT_SELECTIONS.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
    }

    /**
     * Move a complete displaced stack out of the working slot.
     * Prefer the main inventory, then use another empty hotbar slot as a
     * fallback. Never use the protected working slot or a slot holding a
     * borrowed belt item, and never split the displaced stack.
     */
    private static boolean moveWholeStackToMainInventory(ServerPlayer player, ItemStack stack, int protectedSlot) {
        if (stack.isEmpty()) return true;
        var inventory = player.getInventory();
        Map<Integer, ActiveBeltSelection> active = ACTIVE_BELT_SELECTIONS.getOrDefault(player.getUUID(), Map.of());

        for (int slot = 9; slot < 36; slot++) {
            ItemStack target = inventory.getItem(slot);
            if (target.isEmpty() && stack.getCount() <= stack.getMaxStackSize()) {
                inventory.setItem(slot, stack.copy());
                inventory.setChanged();
                return true;
            }
            if (!target.isEmpty() && ItemStack.isSameItemSameComponents(target, stack)
                    && target.getMaxStackSize() - target.getCount() >= stack.getCount()) {
                target.grow(stack.getCount());
                inventory.setChanged();
                return true;
            }
        }

        // A free hotbar slot is still usable storage; do not mistake it for a full inventory.
        for (int slot = 0; slot < 9; slot++) {
            if (slot == protectedSlot || active.containsKey(slot)) continue;
            if (inventory.getItem(slot).isEmpty() && stack.getCount() <= stack.getMaxStackSize()) {
                inventory.setItem(slot, stack.copy());
                inventory.setChanged();
                return true;
            }
        }
        return false;
    }

    private static BeltLocation findBelt(ServerPlayer player) {
        ItemStack equipped = AccessoryCompat.getEquippedBelt(player);
        ItemStack firstEmptyBelt = ItemStack.EMPTY;
        if (!equipped.isEmpty() && equipped.getItem() instanceof UtilityBeltItem) {
            // Prefer a belt that actually contains tools. An empty equipped belt
            // must not hide a stocked belt elsewhere in the player's inventory.
            if (!new BeltInventory(equipped).isEmpty()) {
                return new BeltLocation(equipped, () -> AccessoryCompat.syncEquippedBelt(player, equipped));
            }
            firstEmptyBelt = equipped;
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!(stack.getItem() instanceof UtilityBeltItem)) continue;
            if (firstEmptyBelt.isEmpty()) firstEmptyBelt = stack;
            if (!new BeltInventory(stack).isEmpty()) {
                return new BeltLocation(stack, player.getInventory()::setChanged);
            }
        }
        if (firstEmptyBelt.isEmpty()) return null;
        if (firstEmptyBelt == equipped) {
            return new BeltLocation(equipped, () -> AccessoryCompat.syncEquippedBelt(player, equipped));
        }
        return new BeltLocation(firstEmptyBelt, player.getInventory()::setChanged);
    }

    public static void openBelt(ServerPlayer player) {
        BeltLocation location = findBelt(player);
        if (location == null || location.stack().isEmpty()) return;
        BeltInventory inventory = new BeltInventory(location.stack(), location.update());
        player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                (syncId, playerInventory, p) -> new BeltContainer(syncId, playerInventory, inventory),
                net.minecraft.network.chat.Component.translatable("container.universalutilitybelt.belt")));
    }

    private static void swapInventoryTool(ServerPlayer player, int inventorySlot) {
        var inventory = player.getInventory();
        // Player inventory indices 9-35 are the main inventory. Keep armor
        // (36-39) and offhand (40) out of tool swapping.
        if (inventorySlot < 9 || inventorySlot >= 36) return;
        PermanentToolSlotSettings permanent = permanentToolSlot(player);
        int selected = permanent.enabled() ? permanent.slot() : inventory.getSelectedSlot();
        ItemStack selectedStack = inventory.getItem(selected);
        ItemStack inventoryStack = inventory.getItem(inventorySlot);
        // A loan is bound to its tracked hotbar slot and marker. Neither side of a
        // permanent/inventory swap may move a borrowed stack out from under that record.
        Map<Integer, ActiveBeltSelection> active = ACTIVE_BELT_SELECTIONS.getOrDefault(player.getUUID(), Map.of());
        if (inventoryStack.isEmpty() || isBorrowedStack(inventoryStack) || isBorrowedStack(selectedStack)
                || active.containsKey(selected) || selectedStack.getItem() instanceof UtilityBeltItem) return;

        inventory.setItem(selected, inventoryStack);
        inventory.setItem(inventorySlot, selectedStack);
        if (permanent.enabled()) {
            inventory.setSelectedSlot(selected);
            ServerPlayNetworking.send(player, new com.universalutilitybelt.network.SelectHotbarSlotPayload(selected));
        }
        inventory.setChanged();
        player.containerMenu.broadcastChanges();
    }

    private static void swapHotbarTool(ServerPlayer player, int hotbarSlot) {
        var inventory = player.getInventory();
        if (hotbarSlot < 0 || hotbarSlot >= 9) return;
        PermanentToolSlotSettings permanent = permanentToolSlot(player);
        int selected = permanent.enabled() ? permanent.slot() : inventory.getSelectedSlot();
        if (hotbarSlot == selected) return;
        ItemStack selectedStack = inventory.getItem(selected);
        ItemStack toolStack = inventory.getItem(hotbarSlot);
        Map<Integer, ActiveBeltSelection> active = ACTIVE_BELT_SELECTIONS.getOrDefault(player.getUUID(), Map.of());
        // When the mining target changes, an automatic loan must be returned
        // before moving a suitable ordinary hotbar tool into the working slot.
        ActiveBeltSelection automaticLoan = active.get(selected);
        if (automaticLoan != null && automaticLoan.automaticToolSelection()) {
            deactivateBeltItem(player, automaticLoan);
            selectedStack = inventory.getItem(selected);
            active = ACTIVE_BELT_SELECTIONS.getOrDefault(player.getUUID(), Map.of());
        }
        if (toolStack.isEmpty() || isBorrowedStack(toolStack) || isBorrowedStack(selectedStack)
                || active.containsKey(hotbarSlot) || active.containsKey(selected)
                || selectedStack.getItem() instanceof UtilityBeltItem) return;

        // Move the existing hotbar tool into the player's fixed working slot.
        // The displaced stack (often empty) goes back into the tool's old slot.
        inventory.setItem(selected, toolStack);
        inventory.setItem(hotbarSlot, selectedStack);
        if (permanent.enabled()) {
            inventory.setSelectedSlot(selected);
            ServerPlayNetworking.send(player, new com.universalutilitybelt.network.SelectHotbarSlotPayload(selected));
        }
        inventory.setChanged();
        player.containerMenu.broadcastChanges();
    }

    /**
     * All bucket containers are treated as held utility items, not just water/lava.
     * BucketItem covers empty buckets and filled mob/fish buckets; milk and powder
     * snow use dedicated item classes, so include those explicitly.
     */
    public static boolean isBucketStack(ItemStack stack) {
        return !stack.isEmpty() && isBucketItem(stack.getItem());
    }

    /** Bucket identity is preserved across empty/full container transformations. */
    private static boolean isBucketItem(Item item) {
        return item instanceof BucketItem || item == Items.MILK_BUCKET || item == Items.POWDER_SNOW_BUCKET;
    }

    /** Find the active borrow record from the identity carried by an item stack. */
    private static ActiveBeltSelection findActiveSelection(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return null;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        String trackingId = data == null ? "" : data.copyTag().getString(BORROWED_TRACKING_KEY).orElse("");
        if (trackingId.isEmpty()) return null;
        for (ActiveBeltSelection candidate : ACTIVE_BELT_SELECTIONS.getOrDefault(player.getUUID(), Map.of()).values()) {
            if (trackingId.equals(candidate.trackingId())) return candidate;
        }
        // Unequipping or moving the issuing belt can transition a loan into the
        // pending map while its borrowed stack remains accessible. A manual
        // return must resolve that same loan instead of treating its tracking
        // marker as an orphan and allowing a normal inventory swap.
        for (ActiveBeltSelection candidate : PENDING_BORROWED_RETURNS.getOrDefault(player.getUUID(), Map.of()).values()) {
            if (trackingId.equals(candidate.trackingId())) return candidate;
        }
        return null;
    }

    /**
     * Radial right-click. Exchanges the item in the selected hotbar slot with the clicked belt slot:
     * the belt tool goes to the hand as an ordinary item (it is NOT tracked as borrowed), and the
     * held item is stored in that belt slot. With an empty hand this simply takes the tool out.
     * Everything is validated here because the client view may be stale or the payload forged.
     */
    /** Return a borrowed stack placed on the cursor to the belt that issued the loan. */
    public static boolean returnBorrowedCursor(ServerPlayer player, ItemStack cursor) {
        ActiveBeltSelection selection = findActiveSelection(player, cursor);
        if (selection == null) return false;
        deactivateBeltItem(player, selection);
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "Returned to original belt slot " + (selection.beltSlot() + 1) + "."), true);
        return true;
    }

    private static void swapWithBeltSlot(ServerPlayer player, int beltSlot) {
        if (beltSlot < 0 || beltSlot >= UtilityBeltItem.SLOT_COUNT) return;
        var inventory = player.getInventory();
        int selected = inventory.getSelectedSlot();
        ItemStack held = inventory.getItem(selected);
        if (held.getItem() instanceof UtilityBeltItem) return;

        // A borrowed tool is tracked by its hotbar slot and tracking ID; swapping it out would orphan the record.
        if (!held.isEmpty() && (isBorrowedStack(held) || findActiveSelection(player, held) != null)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "Return the borrowed tool first (left-click it again)."), true);
            return;
        }
        if (ACTIVE_BELT_SELECTIONS.getOrDefault(player.getUUID(), Map.of()).containsKey(selected)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "That hotbar slot holds a borrowed belt tool. Pick another slot to swap."), true);
            return;
        }

        BeltLocation location = findBelt(player);
        if (location == null || location.stack().isEmpty() || held == location.stack()) return;
        BeltInventory beltInventory = new BeltInventory(location.stack(), location.update());
        if (beltSlot >= beltInventory.getContainerSize()) return;
        ItemStack beltStack = beltInventory.getItem(beltSlot);
        if (beltStack.isEmpty()) return;
        if (!held.isEmpty() && !beltInventory.canPlaceItem(beltSlot, held)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "That item can't be stored in the belt."), true);
            return;
        }

        // Copy both sides first, then assign, so neither stack can be duplicated or lost.
        ItemStack toHand = beltStack.copy();
        // A permanent withdrawal must never inherit an old borrowed-tool identity.
        // This keeps Auto Return from treating the withdrawn item as an outstanding loan.
        if (isBorrowedStack(toHand)) {
            CustomData.update(DataComponents.CUSTOM_DATA, toHand, tag -> tag.remove(BORROWED_TRACKING_KEY));
        }
        ItemStack toBelt = held.copy();
        beltInventory.setItem(beltSlot, toBelt);
        inventory.setItem(selected, toHand);
        inventory.setChanged();
        player.containerMenu.broadcastChanges();
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "Swapped with belt slot " + (beltSlot + 1) + "."), true);
    }

    private static int depositToBeltSlot(ServerPlayer player, int beltSlot) {
        var inventory = player.getInventory();
        int selected = inventory.getSelectedSlot();
        ItemStack cursor = player.containerMenu.getCarried();
        ItemStack hotbar = inventory.getItem(selected);
        clearOrphanedBorrowedTracking(player, hotbar);

        if (beltSlot < 0 || beltSlot >= UtilityBeltItem.SLOT_COUNT) {
            LOGGER.warn("[Belt/Radial] REJECT pouch={} reason=invalid_pouch selectedHotbar={} cursor={} hotbar={}",
                    beltSlot, selected, describeRadialStack(cursor), describeRadialStack(hotbar));
            return 0;
        }

        BeltLocation beltLocation = findBelt(player);
        if (beltLocation == null || beltLocation.stack().isEmpty()) {
            LOGGER.warn("[Belt/Radial] REJECT pouch={} reason=no_belt selectedHotbar={} cursor={} hotbar={}",
                    beltSlot, selected, describeRadialStack(cursor), describeRadialStack(hotbar));
            return 0;
        }

        BeltInventory beltInventory = new BeltInventory(beltLocation.stack(), beltLocation.update());
        if (beltSlot >= beltInventory.getContainerSize()) {
            LOGGER.warn("[Belt/Radial] REJECT pouch={} reason=outside_tier_capacity capacity={} selectedHotbar={} cursor={} hotbar={}",
                    beltSlot, beltInventory.getContainerSize(), selected,
                    describeRadialStack(cursor), describeRadialStack(hotbar));
            return 0;
        }

        ItemStack existing = beltInventory.getItem(beltSlot);
        ActiveBeltSelection selectedActive = ACTIVE_BELT_SELECTIONS
                .getOrDefault(player.getUUID(), Map.of()).get(selected);
        ActiveBeltSelection hotbarBorrowed = findActiveSelection(player, hotbar);
        if (hotbarBorrowed == null && selectedActive != null
                && repairTransformedBucketTracking(player, selectedActive, hotbar)) {
            hotbarBorrowed = selectedActive;
        }

        // The radial wheel has always acted on the selected hotbar stack.
        // Do not let an unrelated inventory cursor stack take priority here.
        boolean hotbarFits = hotbarBorrowed != null || com.universalutilitybelt.inventory.BeltDeposit
                .canDepositIntoSlot(beltLocation.stack(), beltSlot, hotbar);
        ItemStack held = hotbarFits ? hotbar : ItemStack.EMPTY;
        if (held.isEmpty()) {
            String reason = hotbar.isEmpty() ? "selected_hotbar_empty"
                    : "selected_hotbar_does_not_fit_pouch";
            LOGGER.warn("[Belt/Radial] REJECT pouch={} reason={} capacity={} existing={} selectedHotbar={} cursor={} hotbarFits={}",
                    beltSlot, reason, beltInventory.getContainerSize(),
                    describeRadialStack(existing), selected, describeRadialStack(cursor), hotbarFits);
            return 0;
        }

        LOGGER.info("[Belt/Radial] TRACE pouch={} source=hotbar item={} selectedHotbar={} cursor={} hotbarFits={} existing={}",
                beltSlot, describeRadialStack(held), selected,
                describeRadialStack(cursor), hotbarFits, describeRadialStack(existing));

        // Returning a borrowed tool is a successful radial action, but it is
        // handled by the borrow tracker rather than as a new deposit.
        ActiveBeltSelection borrowed = hotbarBorrowed;
        if (borrowed != null) {
            deactivateBeltItem(player, borrowed);
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "Returned to original belt slot " + (borrowed.beltSlot() + 1) + "."), true);
            return 1;
        }

        int moved = com.universalutilitybelt.inventory.BeltDeposit.depositIntoSlot(
                beltLocation.stack(), beltSlot, beltLocation.update(), held);
        if (moved <= 0) {
            LOGGER.warn("[Belt/Radial] REJECT pouch={} reason=deposit_transaction_returned_zero source={} item={} existing={} selectedHotbar={} cursor={} hotbar={}",
                    beltSlot, "hotbar", describeRadialStack(held),
                    describeRadialStack(existing), selected, describeRadialStack(cursor),
                    describeRadialStack(hotbar));
            return 0;
        }

        LOGGER.info("[Belt/Radial] ACCEPT pouch={} moved={} source=hotbar remaining={}",
                beltSlot, moved, describeRadialStack(held));
        inventory.setItem(selected, held.isEmpty() ? ItemStack.EMPTY : held);
        inventory.setChanged();
        player.containerMenu.broadcastChanges();
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "Item deposited into belt slot " + (beltSlot + 1) + "."), true);
        return moved;
    }

    private static String describeRadialStack(ItemStack stack) {
        return stack.isEmpty() ? "empty"
                : stack.getHoverName().getString() + "x" + stack.getCount();
    }

    /** Deposit the server-authoritative cursor stack into the belt without opening its menu. */
    private static void depositCursorItem(ServerPlayer player) {
        ItemStack carried = player.containerMenu.getCarried();
        if (carried.isEmpty() || carried.getItem() instanceof UtilityBeltItem) return;
        ActiveBeltSelection borrowed = findActiveSelection(player, carried);
        if (borrowed != null) {
            deactivateBeltItem(player, borrowed);
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "Returned to original belt slot " + (borrowed.beltSlot() + 1) + "."), true);
            return;
        }
        if (isBorrowedToolStack(carried)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "This borrowed tool has no active return record."), true);
            return;
        }
        clearOrphanedBorrowedTracking(player, carried);
        BeltLocation location = findBelt(player);
        if (location == null || location.stack().isEmpty()) return;

        int moved = com.universalutilitybelt.inventory.BeltDeposit.deposit(
                location.stack(), location.update(), carried);
        if (moved <= 0) return;

        player.containerMenu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }

    private static void depositHeldItem(ServerPlayer player) {
        int selected = player.getInventory().getSelectedSlot();
        ItemStack held = player.getInventory().getItem(selected);
        ActiveBeltSelection active = findActiveSelection(player, held);
        if (active == null) {
            ActiveBeltSelection selectedActive = ACTIVE_BELT_SELECTIONS
                    .getOrDefault(player.getUUID(), Map.of()).get(selected);
            if (selectedActive != null && repairTransformedBucketTracking(player, selectedActive, held)) active = selectedActive;
        }
        if (active != null) {
            deactivateBeltItem(player, active);
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Tool returned to the belt."), true);
            return;
        }

        // Ordinary items are not belt contents. Only tracked borrowed tools
        // can be returned through this action.
    }

    /** True if this exact belt stack is still equipped or in the player's inventory. */
    /**
     * Rebind outstanding borrowed-tool records when a belt is upgraded in the
     * crafting grid. The crafted result inherits the old belt's pouch data, so
     * its outstanding loans must follow that same data instead of being
     * returned to a stale stack or redirected to whichever belt is found first.
     */
    public static void onBeltUpgradeCrafted(ServerPlayer player, ItemStack oldBelt, ItemStack upgradedBelt) {
        if (player == null || oldBelt == null || oldBelt.isEmpty()
                || upgradedBelt == null || upgradedBelt.isEmpty()
                || !(upgradedBelt.getItem() instanceof UtilityBeltItem)) return;
        boolean changed = false;
        Map<Integer, ActiveBeltSelection> active = ACTIVE_BELT_SELECTIONS.get(player.getUUID());
        if (active != null) {
            for (Map.Entry<Integer, ActiveBeltSelection> entry : new java.util.ArrayList<>(active.entrySet())) {
                ActiveBeltSelection selection = entry.getValue();
                if (!beltIdentity(selection.beltStack()).equals(beltIdentity(oldBelt))) continue;
                active.put(entry.getKey(), new ActiveBeltSelection(upgradedBelt.copy(), selection.beltSlot(),
                        selection.hotbarSlot(), selection.borrowedItem(), selection.previousStack(),
                        selection.automaticToolSelection(), selection.trackingId()));
                changed = true;
            }
        }
        Map<String, ActiveBeltSelection> pending = PENDING_BORROWED_RETURNS.get(player.getUUID());
        if (pending != null) {
            for (Map.Entry<String, ActiveBeltSelection> entry : new java.util.ArrayList<>(pending.entrySet())) {
                ActiveBeltSelection selection = entry.getValue();
                if (!beltIdentity(selection.beltStack()).equals(beltIdentity(oldBelt))) continue;
                pending.put(entry.getKey(), new ActiveBeltSelection(upgradedBelt.copy(), selection.beltSlot(),
                        selection.hotbarSlot(), selection.borrowedItem(), selection.previousStack(),
                        selection.automaticToolSelection(), selection.trackingId()));
                changed = true;
            }
        }
        if (changed) saveSelections(player);
    }

    private static final String BELT_IDENTITY_KEY = "universalutilitybelt_belt_id";

    /** A persistent identity survives ItemStack wrapper replacement during transfers. */
    private static String beltIdentity(ItemStack belt) {
        if (belt == null || belt.isEmpty() || !(belt.getItem() instanceof UtilityBeltItem)) return "";
        CustomData data = belt.get(DataComponents.CUSTOM_DATA);
        return data == null ? "" : data.copyTag().getString(BELT_IDENTITY_KEY).orElse("");
    }

    private static String ensureBeltIdentity(ItemStack belt) {
        String identity = beltIdentity(belt);
        if (!identity.isEmpty()) return identity;
        identity = UUID.randomUUID().toString();
        final String assigned = identity;
        CustomData.update(DataComponents.CUSTOM_DATA, belt, tag -> tag.putString(BELT_IDENTITY_KEY, assigned));
        return identity;
    }

    /** Resolve the same belt after a Trinkets/cursor/inventory transfer. */
    private static BeltLocation findCarriedBelt(ServerPlayer player, String identity) {
        if (identity == null || identity.isEmpty()) return null;
        BeltLocation found = null;
        ItemStack cursor = player.containerMenu == null ? ItemStack.EMPTY : player.containerMenu.getCarried();
        if (beltIdentity(cursor).equals(identity)) found = new BeltLocation(cursor, player.containerMenu::broadcastChanges);

        ItemStack equipped = AccessoryCompat.getEquippedBelt(player);
        if (beltIdentity(equipped).equals(identity)) {
            if (found != null && found.stack() != equipped) return null;
            found = new BeltLocation(equipped, () -> AccessoryCompat.syncEquippedBelt(player, equipped));
        }

        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack candidate = inventory.getItem(i);
            if (!beltIdentity(candidate).equals(identity)) continue;
            if (found != null && found.stack() != candidate) return null;
            found = new BeltLocation(candidate, inventory::setChanged);
        }
        return found;
    }

    private static final String BORROWED_TRACKING_KEY = "universalutilitybelt_borrowed_id";

    /** Attach a per-borrow identity so inventory moves and stack splits remain trackable. */
    private static void markBorrowed(ItemStack stack, String trackingId) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(BORROWED_TRACKING_KEY, trackingId));
    }

    private static boolean isBorrowedStack(ItemStack stack) {
        if (stack.isEmpty()) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && !data.copyTag().getString(BORROWED_TRACKING_KEY).orElse("").isEmpty();
    }

    /** Public guard for transfer paths outside the borrowed-tool lifecycle. */
    public static boolean isBorrowedToolStack(ItemStack stack) {
        return isBorrowedStack(stack);
    }

    /** True when this tracked stack still belongs to a live or pending loan. */
    public static boolean hasActiveBorrowedLoan(ServerPlayer player, ItemStack stack) {
        return player != null && stack != null && !stack.isEmpty()
                && findActiveSelection(player, stack) != null;
    }

    /**
     * Remove stale borrow metadata only when the server has no active or
     * pending loan record for that exact tracking ID. A valid loan is never
     * downgraded to an ordinary item merely because it was moved or its belt
     * is temporarily unavailable.
     */
    public static boolean clearOrphanedBorrowedTracking(ServerPlayer player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty() || !isBorrowedStack(stack)) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        String trackingId = data == null ? "" : data.copyTag().getString(BORROWED_TRACKING_KEY).orElse("");
        if (trackingId.isEmpty()) return false;

        if (findActiveSelection(player, stack) != null
                || PENDING_BORROWED_RETURNS.getOrDefault(player.getUUID(), Map.of()).containsKey(trackingId)) {
            return false;
        }

        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(BORROWED_TRACKING_KEY));
        LOGGER.warn("[Belt/ReturnDiag] RECOVERED orphaned borrowed marker trackingId={} item={}",
                trackingId, stack.getItem());
        return true;
    }

    /** Sweep accessible player storage so stale markers do not remain unusable. */
    private static void clearOrphanedBorrowedMarkers(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            clearOrphanedBorrowedTracking(player, inventory.getItem(slot));
        }
        if (player.containerMenu != null) {
            clearOrphanedBorrowedTracking(player, player.containerMenu.getCarried());
        }
    }

    /**
     * Return a borrowed tool only through the exact belt stack that issued it.
     * The tracking ID, active loan record, belt identity, and player-accessible
     * location are all checked again on the server before restoring the loan.
     */
    public static boolean tryReturnBorrowedTool(ServerPlayer player, ItemStack targetBelt, ItemStack borrowedStack) {
        return tryReturnBorrowedTool(player, targetBelt, borrowedStack, "unspecified");
    }

    /** Same authoritative validation with the originating click path attached to diagnostics. */
    public static boolean tryReturnBorrowedTool(ServerPlayer player, ItemStack targetBelt, ItemStack borrowedStack, String returnPath) {
        if (player == null || targetBelt == null || targetBelt.isEmpty()
                || !(targetBelt.getItem() instanceof UtilityBeltItem)
                || borrowedStack == null || borrowedStack.isEmpty()) {
            LOGGER.warn("[Belt/ReturnDiag] REJECT path={} reason=invalid_arguments", returnPath);
            return false;
        }

        CustomData borrowedData = borrowedStack.get(DataComponents.CUSTOM_DATA);
        String trackingId = borrowedData == null ? "" :
                borrowedData.copyTag().getString(BORROWED_TRACKING_KEY).orElse("");
        ActiveBeltSelection active = findActiveSelection(player, borrowedStack);
        boolean activeLoan = ACTIVE_BELT_SELECTIONS.getOrDefault(player.getUUID(), Map.of()).values()
                .stream().anyMatch(entry -> entry.trackingId().equals(trackingId));
        boolean pendingLoan = PENDING_BORROWED_RETURNS.getOrDefault(player.getUUID(), Map.of()).values()
                .stream().anyMatch(entry -> entry.trackingId().equals(trackingId));
        String targetIdentity = beltIdentity(targetBelt);
        String originalIdentity = active == null ? "" : beltIdentity(active.beltStack());
        boolean hasTracking = !trackingId.isEmpty();
        boolean loanFound = active != null;
        boolean targetHasIdentity = !targetIdentity.isEmpty();
        boolean identityMatches = loanFound && targetHasIdentity && targetIdentity.equals(originalIdentity);
        String beltLocations = describeBeltIdentityLocations(player, targetIdentity);
        boolean beltCarried = findCarriedBelt(player, targetIdentity) != null;
        String trackedLocations = describeTrackedStackLocations(player, trackingId);
        boolean trackedAccessible = hasTracking && hasAccessibleTrackedStack(player, trackingId);

        LOGGER.info("[Belt/ReturnDiag] CHECK path={} trackingId={} active={} pending={} targetUuid={} originalUuid={} " +
                        "loanFound={} targetHasUuid={} uuidMatches={} beltCarried={} trackedAccessible={} beltLocations=[{}] trackedLocations=[{}]",
                returnPath, shortDiagnosticId(trackingId), activeLoan, pendingLoan, shortDiagnosticId(targetIdentity),
                shortDiagnosticId(originalIdentity), loanFound, targetHasIdentity, identityMatches,
                beltCarried, trackedAccessible, beltLocations, trackedLocations);

        if (!loanFound) {
            LOGGER.warn("[Belt/ReturnDiag] REJECT path={} reason=no_active_or_pending_loan trackingId={}", returnPath, shortDiagnosticId(trackingId));
            return false;
        }
        if (!targetHasIdentity) {
            LOGGER.warn("[Belt/ReturnDiag] REJECT path={} reason=clicked_belt_missing_uuid", returnPath);
            return false;
        }
        if (!identityMatches) {
            LOGGER.warn("[Belt/ReturnDiag] REJECT path={} reason=belt_uuid_mismatch targetUuid={} originalUuid={}", returnPath,
                    shortDiagnosticId(targetIdentity), shortDiagnosticId(originalIdentity));
            return false;
        }
        if (!beltCarried) {
            LOGGER.warn("[Belt/ReturnDiag] REJECT path={} reason=original_belt_not_uniquely_found locations=[{}]", returnPath, beltLocations);
            return false;
        }
        if (!trackedAccessible) {
            LOGGER.warn("[Belt/ReturnDiag] REJECT path={} reason=borrowed_tracking_id_not_accessible trackingId={} locations=[{}]", returnPath,
                    shortDiagnosticId(trackingId), trackedLocations);
            return false;
        }

        deactivateBeltItem(player, active);
        LOGGER.info("[Belt/ReturnDiag] SUCCESS path={} trackingId={} beltUuid={}", returnPath,
                shortDiagnosticId(trackingId), shortDiagnosticId(targetIdentity));
        return true;
    }

    /** Short belt UUID for correlated client/server return diagnostics. */
    public static String describeBeltIdentityForDiagnostics(ItemStack belt) {
        return shortDiagnosticId(beltIdentity(belt));
    }

    private static String shortDiagnosticId(String value) {
        if (value == null || value.isEmpty()) return "<missing>";
        return value.length() <= 8 ? value : value.substring(0, 8);
    }

    private static String describeBeltIdentityLocations(ServerPlayer player, String identity) {
        if (identity == null || identity.isEmpty()) return "none:missing-uuid";
        List<String> locations = new java.util.ArrayList<>();
        ItemStack cursor = player.containerMenu == null ? ItemStack.EMPTY : player.containerMenu.getCarried();
        if (beltIdentity(cursor).equals(identity)) locations.add("cursor");
        ItemStack equipped = AccessoryCompat.getEquippedBelt(player);
        if (beltIdentity(equipped).equals(identity)) locations.add("equipped");
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (beltIdentity(inventory.getItem(slot)).equals(identity)) locations.add("inventory:" + slot);
        }
        return locations.isEmpty() ? "none" : String.join(",", locations);
    }

    private static String describeTrackedStackLocations(ServerPlayer player, String trackingId) {
        if (trackingId == null || trackingId.isEmpty()) return "none:missing-tracking-id";
        List<String> locations = new java.util.ArrayList<>();
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (hasTrackingId(inventory.getItem(slot), trackingId)) locations.add("inventory:" + slot);
        }
        if (player.containerMenu != null && hasTrackingId(player.containerMenu.getCarried(), trackingId)) {
            locations.add("cursor");
        }
        return locations.isEmpty() ? "none" : String.join(",", locations);
    }

    private static boolean hasTrackingId(ItemStack stack, String trackingId) {
        if (stack.isEmpty() || trackingId == null || trackingId.isEmpty()) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && trackingId.equals(data.copyTag().getString(BORROWED_TRACKING_KEY).orElse(""));
    }

    /**
     * Vanilla bucket use can replace a bucket stack and discard its custom data.
     * If the borrowed item and its current replacement are both buckets, restore
     * the tracking identity before any return/deposit logic runs. Non-buckets
     * never use this recovery path.
     */
    private static boolean repairTransformedBucketTracking(ServerPlayer player, ActiveBeltSelection selection, ItemStack current) {
        if (current.isEmpty() || !isBucketItem(selection.borrowedItem())
                || !isExpectedBucketTransformation(selection.borrowedItem(), current.getItem())) return false;
        // If the original borrowed stack still exists elsewhere (including
        // the cursor), this slot now contains a different bucket. Never tag it.
        if (hasTrackedStackOutsideSlot(player, selection.trackingId(), selection.hotbarSlot())) return false;
        markBorrowed(current, selection.trackingId());
        return true;
    }

    private static boolean isExpectedBucketTransformation(Item borrowed, Item current) {
        // Every filled vanilla bucket becomes an empty bucket after its contents
        // are placed, poured, milked, or released.
        if (borrowed != Items.BUCKET && isBucketItem(borrowed)) {
            return current == Items.BUCKET;
        }
        // Empty buckets can become any vanilla filled bucket, including fish,
        // axolotl, and tadpole buckets—not just water and lava.
        return borrowed == Items.BUCKET && isFilledVanillaBucket(current);
    }

    private static boolean isFilledVanillaBucket(Item item) {
        return item == Items.WATER_BUCKET || item == Items.LAVA_BUCKET
                || item == Items.MILK_BUCKET || item == Items.POWDER_SNOW_BUCKET
                || item == Items.COD_BUCKET || item == Items.SALMON_BUCKET
                || item == Items.PUFFERFISH_BUCKET || item == Items.TROPICAL_FISH_BUCKET
                || item == Items.AXOLOTL_BUCKET || item == Items.TADPOLE_BUCKET;
    }

    private static boolean hasTrackedStackOutsideSlot(ServerPlayer player, String trackingId, int excludedSlot) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (slot != excludedSlot && hasTrackingId(inventory.getItem(slot), trackingId)) return true;
        }
        return hasTrackingId(player.containerMenu.getCarried(), trackingId);
    }

    /** Find and remove every piece carrying this borrow identity, including split stacks. */
    private static List<ItemStack> takeTrackedStacks(ServerPlayer player, String trackingId) {
        List<ItemStack> found = new java.util.ArrayList<>();
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack candidate = inventory.getItem(slot);
            if (!hasTrackingId(candidate, trackingId)) continue;
            ItemStack returned = candidate.copy();
            CustomData.update(DataComponents.CUSTOM_DATA, returned, tag -> tag.remove(BORROWED_TRACKING_KEY));
            found.add(returned);
            inventory.setItem(slot, ItemStack.EMPTY);
        }

        // The cursor is part of the player's accessible storage. Do not scan
        // arbitrary chest/container slots: opening a chest must not silently
        // pull a pending borrowed item out of storage. It is recovered after
        // the player actually takes it back into their inventory or cursor.
        ItemStack carried = player.containerMenu.getCarried();
        if (hasTrackingId(carried, trackingId)) {
            ItemStack returned = carried.copy();
            CustomData.update(DataComponents.CUSTOM_DATA, returned, tag -> tag.remove(BORROWED_TRACKING_KEY));
            found.add(returned);
            player.containerMenu.setCarried(ItemStack.EMPTY);
        }
        inventory.setChanged();
        player.containerMenu.broadcastChanges();
        return found;
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return;
        player.getInventory().add(stack);
        if (!stack.isEmpty()) {
            player.level().addFreshEntity(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack.copy()));
        }
    }

    /**
     * Restore a cached/displaced stack without creating duplicate piles.
     * Merge with identical item+component stacks across the whole inventory
     * first, then prefer the original slot, then use normal inventory insertion.
     */
    private static void restoreCachedStack(ServerPlayer player, int preferredSlot, ItemStack stack) {
        if (stack.isEmpty()) return;
        var inventory = player.getInventory();

        // Preserve the exact hotbar slot/hand first whenever it is available.
        if (preferredSlot >= 0 && preferredSlot < inventory.getContainerSize()
                && inventory.getItem(preferredSlot).isEmpty()) {
            int moved = Math.min(stack.getCount(), stack.getMaxStackSize());
            inventory.setItem(preferredSlot, stack.copyWithCount(moved));
            stack.shrink(moved);
        }

        // If the original slot is occupied, merge into compatible stacks.
        for (int slot = 0; slot < inventory.getContainerSize() && !stack.isEmpty(); slot++) {
            if (slot == preferredSlot) continue;
            ItemStack target = inventory.getItem(slot);
            if (target.isEmpty() || !ItemStack.isSameItemSameComponents(target, stack)) continue;
            int moved = Math.min(target.getMaxStackSize() - target.getCount(), stack.getCount());
            if (moved > 0) {
                target.grow(moved);
                stack.shrink(moved);
            }
        }

        if (!stack.isEmpty()) giveOrDrop(player, stack);
        inventory.setChanged();
    }

    private static void syncActiveItemToBelt(ActiveBeltSelection active, ServerPlayer player, ItemStack activeStack) {
        // A loan always belongs to the exact belt stack that issued it. Never
        // fall back to findBelt(): after unequipping or upgrading, that could
        // silently put the returned tool into a different belt (or an internal
        // replacement cache). If the original belt is no longer carried, the
        // player keeps the tool rather than corrupting another belt's contents.
        String beltId = beltIdentity(active.beltStack());
        BeltLocation location = findCarriedBelt(player, beltId);
        if (location == null) {
            giveOrDrop(player, activeStack);
            return;
        }
        BeltInventory beltInventory = new BeltInventory(location.stack(), location.update());
        if (!beltInventory.canPlaceItem(active.beltSlot(), activeStack)) {
            giveOrDrop(player, activeStack);
            return;
        }

        // Buckets should consolidate into an existing compatible radial stack
        // before considering the slot they were withdrawn from. This ensures
        // a single bucket returned from a solo slot joins (for example) a stack
        // of 11 buckets elsewhere instead of recreating a second stack.
        if (isBucketStack(activeStack)) {
            for (int i = 0; i < beltInventory.getContainerSize() && !activeStack.isEmpty(); i++) {
                ItemStack target = beltInventory.getItem(i).copy();
                if (!target.isEmpty() && isBucketStack(target)
                        && ItemStack.isSameItemSameComponents(target, activeStack)) {
                    int moved = Math.min(target.getMaxStackSize() - target.getCount(), activeStack.getCount());
                    if (moved > 0) {
                        target.grow(moved);
                        activeStack.shrink(moved);
                        beltInventory.setItem(i, target);
                    }
                }
            }
        }

        // For non-buckets (and any bucket remainder after compatible stacks
        // are full), the original belt slot has priority. If a replacement item
        // was placed there while this loan was pending, move that replacement
        // into player inventory first so the original borrowed item can reclaim
        // its exact belt slot.
        if (!activeStack.isEmpty()) {
            ItemStack original = beltInventory.getItem(active.beltSlot()).copy();
            if (original.isEmpty()) {
                beltInventory.setItem(active.beltSlot(), activeStack.copy());
                activeStack = ItemStack.EMPTY;
            } else if (!ItemStack.isSameItemSameComponents(original, activeStack)
                    && !(isBucketStack(original) && isBucketStack(activeStack))
                    && moveWholeStackToMainInventory(player, original, -1)) {
                beltInventory.setItem(active.beltSlot(), activeStack.copy());
                activeStack = ItemStack.EMPTY;
            } else if (ItemStack.isSameItemSameComponents(original, activeStack)) {
                int moved = Math.min(original.getMaxStackSize() - original.getCount(), activeStack.getCount());
                if (moved > 0) {
                    original.grow(moved);
                    activeStack.shrink(moved);
                    beltInventory.setItem(active.beltSlot(), original);
                }
            }
        }

        // Merge any remaining items into compatible stacks elsewhere.
        for (int i = 0; i < beltInventory.getContainerSize() && !activeStack.isEmpty(); i++) {
            if (i == active.beltSlot()) continue;
            ItemStack target = beltInventory.getItem(i).copy();
            if (!target.isEmpty() && ItemStack.isSameItemSameComponents(target, activeStack)) {
                int moved = Math.min(target.getMaxStackSize() - target.getCount(), activeStack.getCount());
                if (moved > 0) {
                    target.grow(moved);
                    activeStack.shrink(moved);
                    beltInventory.setItem(i, target);
                }
            }
        }
        for (int i = 0; i < beltInventory.getContainerSize() && !activeStack.isEmpty(); i++) {
            if (i == active.beltSlot()) continue;
            if (beltInventory.getItem(i).isEmpty()) {
                int moved = Math.min(activeStack.getCount(), activeStack.getMaxStackSize());
                beltInventory.setItem(i, activeStack.copyWithCount(moved));
                activeStack.shrink(moved);
            }
        }
        // If the belt has no compatible/empty slot, keep the remainder.
        giveOrDrop(player, activeStack);
    }

    private static void deactivateBeltItem(ServerPlayer player, ActiveBeltSelection active) {
        var inventory = player.getInventory();
        // Locate the borrowed stack by its unique identity, not its former hotbar
        // index. If it is in a chest or another inaccessible container, preserve
        // the complete loan record instead of discarding its cached displaced item.
        List<ItemStack> borrowedStacks = takeTrackedStacks(player, active.trackingId());
        if (borrowedStacks.isEmpty()) {
            Map<Integer, ActiveBeltSelection> selections = ACTIVE_BELT_SELECTIONS.get(player.getUUID());
            if (selections != null && selections.get(active.hotbarSlot()) != null
                    && selections.get(active.hotbarSlot()).trackingId().equals(active.trackingId())) {
                selections.remove(active.hotbarSlot());
                if (selections.isEmpty()) ACTIVE_BELT_SELECTIONS.remove(player.getUUID());
            }
            // The borrowed item is currently inaccessible (for example, it
            // broke or was moved into another container). The displaced hotbar
            // stack is still ours to restore now; it must not remain attached to
            // the pending loan, or later pickups of that item type can be pulled
            // into the hidden cache.
            restoreCachedStack(player, active.hotbarSlot(), active.previousStack().copy());
            ActiveBeltSelection pendingReturn = new ActiveBeltSelection(
                    active.beltStack(), active.beltSlot(), active.hotbarSlot(),
                    active.borrowedItem(), ItemStack.EMPTY,
                    active.automaticToolSelection(), active.trackingId());
            PENDING_BORROWED_RETURNS.computeIfAbsent(player.getUUID(), id -> new HashMap<>())
                    .put(active.trackingId(), pendingReturn);
            saveSelections(player);
            return;
        }

        // Restore the cached stack only after the borrowed item has actually been
        // recovered. The pending record is independent of any newer loan in the
        // same hotbar slot, so completing it cannot clear that newer selection.
        ItemStack previous = active.previousStack().copy();
        restoreCachedStack(player, active.hotbarSlot(), previous);
        for (ItemStack borrowed : borrowedStacks) syncActiveItemToBelt(active, player, borrowed);
        inventory.setChanged();
        Map<Integer, ActiveBeltSelection> selections = ACTIVE_BELT_SELECTIONS.get(player.getUUID());
        if (selections != null && selections.get(active.hotbarSlot()) != null
                && selections.get(active.hotbarSlot()).trackingId().equals(active.trackingId())) {
            selections.remove(active.hotbarSlot());
            if (selections.isEmpty()) ACTIVE_BELT_SELECTIONS.remove(player.getUUID());
        }
        Map<String, ActiveBeltSelection> pending = PENDING_BORROWED_RETURNS.get(player.getUUID());
        if (pending != null) {
            pending.remove(active.trackingId());
            if (pending.isEmpty()) PENDING_BORROWED_RETURNS.remove(player.getUUID());
        }
        saveSelections(player);
        player.containerMenu.broadcastChanges();
    }

    private static boolean hasAccessibleTrackedStack(ServerPlayer player, String trackingId) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (hasTrackingId(inventory.getItem(slot), trackingId)) return true;
        }
        return hasTrackingId(player.containerMenu.getCarried(), trackingId);
    }

    /** Retry pending loans only after the player retrieves their borrowed stack. */
    private static void completePendingReturns(ServerPlayer player) {
        Map<String, ActiveBeltSelection> pending = PENDING_BORROWED_RETURNS.get(player.getUUID());
        if (pending == null || pending.isEmpty()) return;
        for (ActiveBeltSelection selection : new java.util.ArrayList<>(pending.values())) {
            if (hasAccessibleTrackedStack(player, selection.trackingId())) {
                deactivateBeltItem(player, selection);
            }
        }
    }

    /** Return Auto Return-enabled loans before opening an interactive container block. */
    public static void returnAutoReturnTools(ServerPlayer player) {
        Map<Integer, ActiveBeltSelection> active = ACTIVE_BELT_SELECTIONS.get(player.getUUID());
        if (active != null) {
            for (ActiveBeltSelection selection : new java.util.ArrayList<>(active.values())) {
                PermanentToolSlotSettings permanent = permanentToolSlot(player);
                boolean protectedPermanentSlot = permanent.enabled()
                        && permanent.slot() == selection.hotbarSlot();
                if (!protectedPermanentSlot && autoReturnEnabled(player, selection.beltSlot())) {
                    deactivateBeltItem(player, selection);
                }
            }
        }
        completePendingReturns(player);
    }

    /** Return every accessible borrowed tool, preserving inaccessible loans for later recovery. */
    private static void returnAllBorrowed(ServerPlayer player) {
        Map<Integer, ActiveBeltSelection> active = ACTIVE_BELT_SELECTIONS.get(player.getUUID());
        // An open belt screen holds an older copy that would overwrite the return.
        if (player.containerMenu instanceof BeltContainer) player.closeContainer();
        if (active != null) {
            for (ActiveBeltSelection selection : new java.util.ArrayList<>(active.values())) {
                deactivateBeltItem(player, selection);
            }
        }
        completePendingReturns(player);
    }

    private static boolean isToolStack(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(ItemTags.AXES) || stack.is(ItemTags.PICKAXES)
                || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES)
                || stack.is(Items.SHEARS) || stack.is(Items.BRUSH));
    }

    private static PermanentToolSlotSettings permanentToolSlot(ServerPlayer player) {
        return PERMANENT_TOOL_SLOTS.getOrDefault(player.getUUID(), new PermanentToolSlotSettings(false, 8));
    }

    private static void configurePermanentToolSlot(ServerPlayer player, boolean enabled, int slot) {
        if (slot < 0 || slot >= 9) return;
        PermanentToolSlotSettings old = permanentToolSlot(player);
        if (old.enabled() && (!enabled || old.slot() != slot)) {
            ActiveBeltSelection active = activeSelections(player).get(old.slot());
            if (active != null) {
                // Reconfigure through the normal return path even while belt power is
                // off. Power-off pauses automation; it must not discard cached stacks
                // or the tracking identity of an item that is still borrowed.
                deactivateBeltItem(player, active);
            }
        }
        if (enabled) {
            ItemStack occupying = player.getInventory().getItem(slot);
            ActiveBeltSelection alreadyBorrowed = activeSelections(player).get(slot);
            if (!occupying.isEmpty() && alreadyBorrowed == null && !isToolStack(occupying)) {
                if (occupying.getItem() instanceof UtilityBeltItem || !moveWholeStackToMainInventory(player, occupying, slot)) {
                    player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                            "Permanent Tool Slot not enabled: clear hotbar slot " + (slot + 1) + " or make room in your inventory."), true);
                    return;
                }
                player.getInventory().setItem(slot, ItemStack.EMPTY);
            }
        }
        PERMANENT_TOOL_SLOTS.put(player.getUUID(), new PermanentToolSlotSettings(enabled, slot));
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        // Only enabling the feature needs confirmation. In particular, do not
        // emit a "disabled" action-bar message when the client syncs its saved
        // setting on join; that sync is configuration restoration, not a user
        // action performed in the world.
        if (enabled && (!old.enabled() || old.slot() != slot)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "Permanent Tool Slot enabled: hotbar slot " + (slot + 1) + "."), true);
        }
    }

    /** Return automatic loans when the mining target changes to an unsuitable tool category. */
    private static void returnAutomaticToolSelections(ServerPlayer player) {
        Map<Integer, ActiveBeltSelection> selections = ACTIVE_BELT_SELECTIONS.get(player.getUUID());
        if (selections == null) return;
        for (ActiveBeltSelection selection : new java.util.ArrayList<>(selections.values())) {
            if (selection.automaticToolSelection()) deactivateBeltItem(player, selection);
        }
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }

    private static void toggleActiveBeltItem(ServerPlayer player, int slot, boolean takeWholeStack, boolean automaticToolSelection) {
        if (slot < 0 || slot >= UtilityBeltItem.SLOT_COUNT) return;
        Map<Integer, ActiveBeltSelection> active = activeSelections(player);
        for (ActiveBeltSelection selection : new java.util.ArrayList<>(active.values())) {
            if (selection.beltSlot() == slot) {
                PermanentToolSlotSettings currentPermanent = permanentToolSlot(player);
                if (automaticToolSelection && currentPermanent.enabled()) {
                    if (selection.hotbarSlot() == currentPermanent.slot()) {
                        player.getInventory().setSelectedSlot(currentPermanent.slot());
                        ServerPlayNetworking.send(player, new com.universalutilitybelt.network.SelectHotbarSlotPayload(currentPermanent.slot()));
                        return;
                    }
                    // A manually borrowed copy of this tool is returned first;
                    // the automatic selection then borrows it into the reserved slot.
                    deactivateBeltItem(player, selection);
                    break;
                }
                deactivateBeltItem(player, selection);
                return;
            }
        }
        BeltLocation location = findBelt(player);
        if (location == null || location.stack().isEmpty()) return;
        if (slot >= new BeltInventory(location.stack()).getContainerSize()) return;

        PermanentToolSlotSettings permanent = permanentToolSlot(player);
        boolean usePermanentSlot = automaticToolSelection && permanent.enabled();
        int targetSlot = usePermanentSlot ? permanent.slot() : player.getInventory().getSelectedSlot();
        // Automatic tool selection is always a replacement operation: it must
        // keep one stable working hotbar slot even when this belt slot has
        // per-slot Auto Return disabled. Manual borrowing still honors the toggle.
        boolean returnThisItem = automaticToolSelection || autoReturnEnabled(player, slot);

        // With Auto Return enabled for both tools, replace the currently held
        // borrowed tool in-place. Returning it first restores its displaced stack
        // to this same hotbar slot, which becomes the new tool's previous stack.
        ActiveBeltSelection selectedActive = active.get(targetSlot);

        // The client can briefly report the previous hotbar selection while a
        // radial choice is being processed. If the selected slot has no tracked
        // borrowed tool, fall back to an existing Auto Return-enabled tool so
        // the very first tool-to-tool change replaces it instead of placing the
        // next tool into another inventory slot.
        if (!usePermanentSlot && selectedActive == null && (returnThisItem || automaticToolSelection)) {
            for (ActiveBeltSelection candidate : active.values()) {
                if (automaticToolSelection || autoReturnEnabled(player, candidate.beltSlot())) {
                    selectedActive = candidate;
                    targetSlot = candidate.hotbarSlot();
                    break;
                }
            }
        }

        // Automatic tool selection always reuses the current borrowed-tool
        // working slot. Per-slot Auto Return governs manual hotbar changes,
        // not automatic swaps between tools needed for the block being mined.
        if (selectedActive != null
                && (automaticToolSelection
                    || (returnThisItem && autoReturnEnabled(player, selectedActive.beltSlot())))) {
            targetSlot = selectedActive.hotbarSlot();
            deactivateBeltItem(player, selectedActive);
            active = activeSelections(player);

            // Deactivation writes the returned tool into the belt's container.
            // Re-find the belt and create a fresh inventory snapshot only now;
            // using the snapshot from before deactivation would overwrite that
            // returned tool when the newly selected item is removed.
            location = findBelt(player);
            if (location == null || location.stack().isEmpty()) return;
        }

        // Auto Return OFF keeps the multi-slot behavior: preserve the currently
        // borrowed tool and place the next one in another available hotbar slot.
        if (active.containsKey(targetSlot)) {
            targetSlot = -1;
            for (int i = 0; i < 9; i++) if (!active.containsKey(i) && player.getInventory().getItem(i).isEmpty()) { targetSlot = i; break; }
            if (targetSlot < 0) for (int i = 0; i < 9; i++) if (!active.containsKey(i)) { targetSlot = i; break; }
            if (targetSlot < 0) {
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal("All hotbar slots are already holding borrowed belt items."), true);
                return;
            }
        }

        // Always load the belt contents after any return/cache operation above.
        BeltInventory beltInventory = new BeltInventory(location.stack(), location.update());
        ItemStack utility = beltInventory.getItem(slot);
        if (utility.isEmpty() || !beltInventory.canPlaceItem(slot, utility)) return;

        ItemStack held = player.getInventory().getItem(targetSlot);
        // The reserved slot never stores a displaced stack in the belt's hidden selection cache.
        if (usePermanentSlot && !held.isEmpty()) {
            if (held.getItem() instanceof UtilityBeltItem || !moveWholeStackToMainInventory(player, held, targetSlot)) {
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                        "Permanent Tool Slot is full: make room in your inventory before switching tools."), true);
                return;
            }
            player.getInventory().setItem(targetSlot, ItemStack.EMPTY);
            held = ItemStack.EMPTY;
        }
        // Displacing the belt itself would save an old copy of it and duplicate the tool.
        if (held == location.stack()) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Select a different slot than the belt."), true);
            return;
        }
        ItemStack previous = usePermanentSlot ? ItemStack.EMPTY : held.copy();
        if (!usePermanentSlot && !returnThisItem && !held.isEmpty() && moveWholeStackToMainInventory(player, held, targetSlot)) previous = ItemStack.EMPTY;

        ItemStack heldUtility;
        if (!takeWholeStack && isBucketStack(utility) && utility.getCount() > 1) {
            heldUtility = utility.split(1);
            beltInventory.setItem(slot, utility);
        } else {
            heldUtility = utility.copy();
            beltInventory.setItem(slot, ItemStack.EMPTY);
        }
        // Assign before recording the loan; ordinary belt transfers preserve
        // this custom-data identity even when the Java ItemStack wrapper changes.
        ensureBeltIdentity(location.stack());
        String trackingId = UUID.randomUUID().toString();
        markBorrowed(heldUtility, trackingId);
        player.getInventory().setItem(targetSlot, heldUtility);
        player.getInventory().setSelectedSlot(targetSlot);
        ServerPlayNetworking.send(player, new com.universalutilitybelt.network.SelectHotbarSlotPayload(targetSlot));
        player.getInventory().setChanged();
        active.put(targetSlot, new ActiveBeltSelection(location.stack().copy(), slot, targetSlot, heldUtility.getItem(), previous, automaticToolSelection, trackingId));
        saveSelections(player);
        player.containerMenu.broadcastChanges();
    }

    /**
     * Routes only the newly picked-up portion of an item stack into cached
     * displaced stacks. This is called from the ground-item pickup path before
     * vanilla inserts the remainder into the player's inventory.
     */
    public static void routePickupIntoCachedStacks(ServerPlayer player, ItemStack pickup) {
        if (pickup == null || pickup.isEmpty()) return;

        Map<Integer, ActiveBeltSelection> active = activeSelections(player);
        boolean changed = false;

        for (ActiveBeltSelection selection : new java.util.ArrayList<>(active.values())) {
            if (pickup.isEmpty()) break;

            ItemStack cached = selection.previousStack().copy();
            if (cached.isEmpty()
                    || !ItemStack.isSameItemSameComponents(pickup, cached)
                    || cached.getCount() >= cached.getMaxStackSize()) {
                continue;
            }

            int moved = Math.min(cached.getMaxStackSize() - cached.getCount(), pickup.getCount());
            if (moved <= 0) continue;

            cached.grow(moved);
            pickup.shrink(moved);

            ActiveBeltSelection updated = new ActiveBeltSelection(selection.beltStack(),
                    selection.beltSlot(), selection.hotbarSlot(), selection.borrowedItem(), cached,
                    selection.automaticToolSelection(), selection.trackingId());
            active.put(selection.hotbarSlot(), updated);
            changed = true;
        }

        Map<String, ActiveBeltSelection> pending = PENDING_BORROWED_RETURNS.get(player.getUUID());
        if (pending != null) {
            for (ActiveBeltSelection selection : new java.util.ArrayList<>(pending.values())) {
                if (pickup.isEmpty()) break;
                ItemStack cached = selection.previousStack().copy();
                if (cached.isEmpty() || !ItemStack.isSameItemSameComponents(pickup, cached)
                        || cached.getCount() >= cached.getMaxStackSize()) continue;
                int moved = Math.min(cached.getMaxStackSize() - cached.getCount(), pickup.getCount());
                if (moved <= 0) continue;
                cached.grow(moved);
                pickup.shrink(moved);
                pending.put(selection.trackingId(), new ActiveBeltSelection(selection.beltStack(),
                        selection.beltSlot(), selection.hotbarSlot(), selection.borrowedItem(), cached,
                        selection.automaticToolSelection(), selection.trackingId()));
                changed = true;
            }
        }

        if (changed) {
            player.getInventory().setChanged();
            saveSelections(player);
        }
    }

    private static void clearActiveIfHotbarChanged(ServerPlayer player) {
        Map<Integer, ActiveBeltSelection> active = ACTIVE_BELT_SELECTIONS.get(player.getUUID());
        if (active == null || active.isEmpty()) return;

        // Check each borrowed item's original hotbar slot, not just the newly
        // selected slot. A bucket can lose its tracking component when vanilla
        // transforms it (water bucket -> empty bucket); repairing it here must
        // happen even if the player switches slots during the same server tick.
        for (ActiveBeltSelection originalSelection : new java.util.ArrayList<>(active.values())) {
            ActiveBeltSelection selection = originalSelection;
            // A carried stack is temporarily outside inventory slots while the
            // player drags it. Keep the loan active until it is placed again.
            if (hasTrackingId(player.containerMenu.getCarried(), selection.trackingId())) continue;
            ItemStack current = player.getInventory().getItem(selection.hotbarSlot());
            boolean tracked = hasTrackingId(current, selection.trackingId());

            // Vanilla bucket use can replace the stack and discard its custom
            // tracking data. Repair it before deciding whether the player has
            // switched away, so a same-tick bucket transformation is returned.
            boolean transformedBucket = !tracked
                    && repairTransformedBucketTracking(player, selection, current);
            if (transformedBucket) {
                tracked = true;
                // A filled bucket becomes an empty bucket as soon as it is used.
                // Treat that vanilla transformation as the end of the borrowed
                // bucket's use: return it to the belt and restore the displaced
                // hotbar stack immediately, rather than leaving that stack cached
                // until the player changes hotbar slots.
                boolean isPermanentSelection = permanentToolSlot(player).enabled()
                        && permanentToolSlot(player).slot() == selection.hotbarSlot();
                if (!isPermanentSelection && autoReturnEnabled(player, selection.beltSlot())) {
                    deactivateBeltItem(player, selection);
                    continue;
                }
            }

            // Auto Return is triggered by leaving the borrowed tool's working
            // hotbar slot, not by the tracking marker disappearing. The marker
            // can still be present in the old slot after the player switches.
            boolean isPermanentSelection = permanentToolSlot(player).enabled()
                    && permanentToolSlot(player).slot() == selection.hotbarSlot();
            boolean switchedAway = player.getInventory().getSelectedSlot() != selection.hotbarSlot();
            if (switchedAway && !isPermanentSelection && autoReturnEnabled(player, selection.beltSlot())) {
                deactivateBeltItem(player, selection);
                continue;
            }

            // If the borrowed item has left all player-accessible storage (for
            // example, it was placed in a chest), detach its loan record even
            // when Auto Return is disabled. This frees the working hotbar slot
            // while preserving the pending return until the item is retrieved.
            if (!tracked && !hasAccessibleTrackedStack(player, selection.trackingId())) {
                deactivateBeltItem(player, selection);
                continue;
            }

            // If the item is still in player inventory but was replaced in its
            // working slot, preserve the existing Auto Return setting.
            if (!tracked && autoReturnEnabled(player, selection.beltSlot())) {
                deactivateBeltItem(player, selection);
            }
        }
    }

    @Override
    public void onInitialize() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(output -> { output.accept(UTILITY_BELT); output.accept(REINFORCED_COPPER_BELT); output.accept(ADVANCED_IRON_BELT); output.accept(EXPERT_GOLD_BELT); output.accept(MASTERWORK_DIAMOND_BELT); output.accept(NETHERITE_BELT); });
        PayloadTypeRegistry.serverboundPlay().register(OpenBeltPayload.TYPE, OpenBeltPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(DepositHeldItemPayload.TYPE, DepositHeldItemPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(DepositCursorItemPayload.TYPE, DepositCursorItemPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(DepositToBeltSlotPayload.TYPE, DepositToBeltSlotPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(com.universalutilitybelt.network.SwapBeltSlotPayload.TYPE, com.universalutilitybelt.network.SwapBeltSlotPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(com.universalutilitybelt.network.DepositOntoBeltPayload.TYPE, com.universalutilitybelt.network.DepositOntoBeltPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(com.universalutilitybelt.network.StoreFromSlotPayload.TYPE, com.universalutilitybelt.network.StoreFromSlotPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SelectBeltSlotPayload.TYPE, SelectBeltSlotPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SwapInventoryToolPayload.TYPE, SwapInventoryToolPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SwapHotbarToolPayload.TYPE, SwapHotbarToolPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ToggleActiveBeltSlotPayload.TYPE, ToggleActiveBeltSlotPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(RecoverCachedItemPayload.TYPE, RecoverCachedItemPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(com.universalutilitybelt.network.RecoverCachedForPickPayload.TYPE, com.universalutilitybelt.network.RecoverCachedForPickPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SetAutoReturnPayload.TYPE, SetAutoReturnPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SetUseOptionsPayload.TYPE, SetUseOptionsPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SetPermanentToolSlotPayload.TYPE, SetPermanentToolSlotPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(com.universalutilitybelt.network.SelectHotbarSlotPayload.TYPE, com.universalutilitybelt.network.SelectHotbarSlotPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(com.universalutilitybelt.network.StoreFromSlotResultPayload.TYPE, com.universalutilitybelt.network.StoreFromSlotResultPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(com.universalutilitybelt.network.RecoverCachedForPickResultPayload.TYPE, com.universalutilitybelt.network.RecoverCachedForPickResultPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(OpenBeltPayload.TYPE, (payload, context) ->
                context.server().execute(() -> openBelt(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(DepositHeldItemPayload.TYPE, (payload, context) ->
                context.server().execute(() -> depositHeldItem(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(DepositCursorItemPayload.TYPE, (payload, context) ->
                context.server().execute(() -> depositCursorItem(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(DepositToBeltSlotPayload.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    int moved = depositToBeltSlot(context.player(), payload.slot());
                    ServerPlayNetworking.send(context.player(), new com.universalutilitybelt.network.StoreFromSlotResultPayload(
                            context.player().containerMenu.containerId, payload.slot(), moved));
                }));
        ServerPlayNetworking.registerGlobalReceiver(com.universalutilitybelt.network.SwapBeltSlotPayload.TYPE, (payload, context) ->
                context.server().execute(() -> swapWithBeltSlot(context.player(), payload.slot())));
        ServerPlayNetworking.registerGlobalReceiver(com.universalutilitybelt.network.DepositOntoBeltPayload.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    int moved = com.universalutilitybelt.inventory.BeltDeposit.handle(
                            context.player(), payload.containerId(), payload.slotIndex(), payload.takeWholeStack());
                    ServerPlayNetworking.send(context.player(), new com.universalutilitybelt.network.StoreFromSlotResultPayload(
                            payload.containerId(), payload.slotIndex(), moved));
                }));
        ServerPlayNetworking.registerGlobalReceiver(com.universalutilitybelt.network.StoreFromSlotPayload.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    int moved = com.universalutilitybelt.inventory.BeltDeposit.handleFromSlot(
                            context.player(), payload.containerId(), payload.slotIndex(), payload.takeWholeStack());
                    ServerPlayNetworking.send(context.player(), new com.universalutilitybelt.network.StoreFromSlotResultPayload(
                            payload.containerId(), payload.slotIndex(), moved));
                }));
        // Automatic selection uses the dedicated reserved slot when enabled;
        // otherwise it retains the standard active-selection behavior.
        ServerPlayNetworking.registerGlobalReceiver(SelectBeltSlotPayload.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    if (payload.slot() == -2) {
                        returnAutomaticToolSelections(context.player());
                    } else if (payload.slot() == -1) {
                        clearActiveIfHotbarChanged(context.player());
                    } else {
                        toggleActiveBeltItem(context.player(), payload.slot(), false, true);
                    }
                }));
        ServerPlayNetworking.registerGlobalReceiver(SwapInventoryToolPayload.TYPE, (payload, context) ->
                context.server().execute(() -> swapInventoryTool(context.player(), payload.slot())));
        ServerPlayNetworking.registerGlobalReceiver(SwapHotbarToolPayload.TYPE, (payload, context) ->
                context.server().execute(() -> swapHotbarTool(context.player(), payload.slot())));
        ServerPlayNetworking.registerGlobalReceiver(ToggleActiveBeltSlotPayload.TYPE, (payload, context) ->
                context.server().execute(() -> toggleActiveBeltItem(context.player(), payload.slot(), payload.takeWholeStack(), payload.automaticToolSelection())));

        ServerPlayNetworking.registerGlobalReceiver(SetPermanentToolSlotPayload.TYPE, (payload, context) ->
                context.server().execute(() -> configurePermanentToolSlot(context.player(), payload.enabled(), payload.slot())));

        ServerPlayNetworking.registerGlobalReceiver(RecoverCachedItemPayload.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    Map<Integer, ActiveBeltSelection> active = ACTIVE_BELT_SELECTIONS.get(context.player().getUUID());
                    if (active != null) for (ActiveBeltSelection selection : new java.util.ArrayList<>(active.values())) {
                        PermanentToolSlotSettings permanent = permanentToolSlot(context.player());
                        if (permanent.enabled() && selection.hotbarSlot() == permanent.slot()) continue;
                        deactivateBeltItem(context.player(), selection);
                    }
                }));
        ServerPlayNetworking.registerGlobalReceiver(com.universalutilitybelt.network.RecoverCachedForPickPayload.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    Map<Integer, ActiveBeltSelection> active = ACTIVE_BELT_SELECTIONS.get(context.player().getUUID());
                    boolean recovered = false;
                    var data = context.player().getMainHandItem().get(DataComponents.CUSTOM_DATA);
                    String id = data == null ? "" : data.copyTag().getString(BORROWED_TRACKING_KEY).orElse("");
                    if (active != null && !id.isEmpty()) for (ActiveBeltSelection selection : new java.util.ArrayList<>(active.values())) {
                        PermanentToolSlotSettings permanent = permanentToolSlot(context.player());
                        if (!id.equals(selection.trackingId())
                                || permanent.enabled() && selection.hotbarSlot() == permanent.slot()) continue;
                        deactivateBeltItem(context.player(), selection);
                        var after = context.player().getMainHandItem().get(DataComponents.CUSTOM_DATA);
                        recovered = after == null || !id.equals(after.copyTag().getString(BORROWED_TRACKING_KEY).orElse(""));
                    }
                    ServerPlayNetworking.send(context.player(), new com.universalutilitybelt.network.RecoverCachedForPickResultPayload(recovered));
                }));
        ServerPlayNetworking.registerGlobalReceiver(SetAutoReturnPayload.TYPE, (payload, context) ->
                context.server().execute(() -> AUTO_RETURN_SETTINGS.computeIfAbsent(context.player().getUUID(), id -> new HashMap<>()).put(payload.slot(), payload.enabled())));
        ServerPlayNetworking.registerGlobalReceiver(SetUseOptionsPayload.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    BELT_POWER_SETTINGS.put(context.player().getUUID(), payload.beltEnabled());
                    BeltRightClickHandler.setOptions(context.player(), payload.beltEnabled(),
                            payload.beltToolUse(), payload.spyglass(), payload.dirtRightClickShovel());
                }));

        ServerTickEvents.END_SERVER_TICK.register(server ->
                server.getPlayerList().getPlayers().forEach(player -> {
                    clearActiveIfHotbarChanged(player);
                    completePendingReturns(player);
                    clearOrphanedBorrowedMarkers(player);
                }));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                server.execute(() -> restoreSelections(handler.player)));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                server.execute(() -> {
                    ServerPlayer player = handler.player;
                    returnAllBorrowed(player);
                    AUTO_RETURN_SETTINGS.remove(player.getUUID());
                    BELT_POWER_SETTINGS.remove(player.getUUID());
                    PERMANENT_TOOL_SLOTS.remove(player.getUUID());
                    BeltRightClickHandler.clearOptions(player);
                }));
        // Preserve pending loan recovery records when the player is cloned on death.
        // ALLOW_DEATH attempts the return first; only unresolved loans remain attached.
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
            List<SavedSelection> saved = oldPlayer.getAttached(SAVED_SELECTIONS);
            if (saved != null && !saved.isEmpty()) newPlayer.setAttached(SAVED_SELECTIONS, List.copyOf(saved));
        });
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer player) returnAllBorrowed(player);
            return true;
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server ->
                server.getPlayerList().getPlayers().forEach(UniversalUtilityBelt::returnAllBorrowed));
        BeltRightClickHandler.register();
        LOGGER.info("Universal Utility Belt initialized.");
    }
}
