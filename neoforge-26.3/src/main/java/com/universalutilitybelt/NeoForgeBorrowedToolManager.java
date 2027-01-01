package com.universalutilitybelt;

import com.mojang.serialization.Codec;
import eu.pb4.trinkets.api.TrinketInventory;
import eu.pb4.trinkets.api.TrinketsApi;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Identity-based borrowed-tool lifecycle shared by both NeoForge targets.
 * Records are keyed by a per-loan UUID stored on the borrowed stack, never by
 * item type or the stack's current inventory slot.
 */
public final class NeoForgeBorrowedToolManager {
    private static final String TRACKING_KEY = "universalutilitybelt_borrowed_id";
    private static final Map<UUID, Map<Integer, Selection>> ACTIVE = new HashMap<>();
    private static final Map<UUID, Map<String, Selection>> PENDING = new HashMap<>();

    public record Selection(int beltSlot, int hotbarSlot, Item borrowedItem,
                            ItemStack previousStack, boolean automatic, String trackingId,
                            String beltIdentity, boolean pending) {
        static final Codec<Selection> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("belt_slot").forGetter(Selection::beltSlot),
                Codec.INT.fieldOf("hotbar_slot").forGetter(Selection::hotbarSlot),
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("borrowed_item").forGetter(Selection::borrowedItem),
                ItemStack.OPTIONAL_CODEC.fieldOf("previous_stack").forGetter(Selection::previousStack),
                Codec.BOOL.fieldOf("automatic").forGetter(Selection::automatic),
                Codec.STRING.fieldOf("tracking_id").forGetter(Selection::trackingId),
                Codec.STRING.optionalFieldOf("belt_identity", "").forGetter(Selection::beltIdentity),
                Codec.BOOL.optionalFieldOf("pending", false).forGetter(Selection::pending)
        ).apply(instance, Selection::new));
    }

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, UniversalUtilityBeltNeoForge.MOD_ID);
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ArrayList<Selection>>> SAVED_SELECTIONS =
            ATTACHMENTS.register("borrowed_items", () -> AttachmentType.builder((java.util.function.Supplier<ArrayList<Selection>>) ArrayList::new)
                    .serialize(Selection.CODEC.listOf().xmap(ArrayList::new, list -> list).fieldOf("selections")).copyOnDeath().build());

    private NeoForgeBorrowedToolManager() {}

    public static void register(net.neoforged.bus.api.IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    private static Map<Integer, Selection> active(ServerPlayer player) {
        return ACTIVE.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
    }

    private static void save(ServerPlayer player) {
        Map<Integer, Selection> active = ACTIVE.getOrDefault(player.getUUID(), Map.of());
        Map<String, Selection> pending = PENDING.getOrDefault(player.getUUID(), Map.of());
        if (active.isEmpty() && pending.isEmpty()) {
            player.removeData(SAVED_SELECTIONS);
            return;
        }
        ArrayList<Selection> saved = new ArrayList<>();
        active.values().forEach(s -> saved.add(new Selection(s.beltSlot(), s.hotbarSlot(),
                s.borrowedItem(), s.previousStack().copy(), s.automatic(), s.trackingId(), s.beltIdentity(), false)));
        pending.values().forEach(s -> saved.add(new Selection(s.beltSlot(), s.hotbarSlot(),
                s.borrowedItem(), s.previousStack().copy(), s.automatic(), s.trackingId(), s.beltIdentity(), true)));
        player.setData(SAVED_SELECTIONS, saved);
    }

    public static void restore(ServerPlayer player) {
        List<Selection> saved = player.getExistingData(SAVED_SELECTIONS).map(list -> (List<Selection>) list).orElse(List.of());
        if (saved.isEmpty()) return;
        for (Selection s : saved) {
            Selection restored = new Selection(s.beltSlot(), s.hotbarSlot(), s.borrowedItem(),
                    s.previousStack().copy(), s.automatic(), s.trackingId(), s.beltIdentity(), s.pending());
            if (s.pending()) PENDING.computeIfAbsent(player.getUUID(), id -> new HashMap<>()).put(s.trackingId(), restored);
            else active(player).put(s.hotbarSlot(), restored);
        }
        returnAll(player);
    }

    public static void toggle(ServerPlayer player, int beltSlot, boolean wholeStack, boolean automatic) {
        if (beltSlot < 0 || beltSlot >= NeoForgeBeltInventory.SIZE) return;
        Map<Integer, Selection> active = active(player);
        for (Selection existing : new ArrayList<>(active.values())) {
            if (existing.beltSlot() == beltSlot) {
                if (automatic && NeoForgeNetwork.permanentSlotEnabled(player)) {
                    if (existing.hotbarSlot() == NeoForgeNetwork.permanentSlotIndex(player)) {
                        NeoForgeNetwork.selectHotbarSlot(player, existing.hotbarSlot());
                        return;
                    }
                    deactivate(player, existing);
                    break;
                }
                deactivate(player, existing);
                return;
            }
        }

        ItemStack beltStack = NeoForgeBeltMenu.findBeltStack(player);
        if (beltStack.isEmpty()) return;
        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(beltStack, player);
        if (beltSlot >= belt.getContainerSize()) return;

        boolean usePermanentSlot = automatic && NeoForgeNetwork.permanentSlotEnabled(player);
        int target = usePermanentSlot
                ? NeoForgeNetwork.permanentSlotIndex(player)
                : player.getInventory().getSelectedSlot();
        // Automatic tool selection always replaces the current working tool,
        // even when that pouch has Auto Return disabled. Manual borrowing still
        // honors the per-pouch setting.
        boolean returnThisItem = automatic || NeoForgeNetwork.autoReturnEnabled(player, beltSlot);
        Selection selectedActive = active.get(target);

        // The selected hotbar slot can briefly lag behind a radial selection.
        // Reuse an existing auto-return loan rather than creating a second
        // working slot for the next tool.
        if (!usePermanentSlot && selectedActive == null && (returnThisItem || automatic)) {
            for (Selection candidate : active.values()) {
                if (automatic || NeoForgeNetwork.autoReturnEnabled(player, candidate.beltSlot())) {
                    selectedActive = candidate;
                    target = candidate.hotbarSlot();
                    break;
                }
            }
        }

        if (selectedActive != null
                && (automatic || (returnThisItem
                    && NeoForgeNetwork.autoReturnEnabled(player, selectedActive.beltSlot())))) {
            target = selectedActive.hotbarSlot();
            deactivate(player, selectedActive);
            active = active(player);

            // Deactivation may have changed the belt's contents or which belt
            // should be selected. Resolve it again before taking the next tool.
            beltStack = NeoForgeBeltMenu.findBeltStack(player);
            if (beltStack.isEmpty()) return;
            belt = new NeoForgeBeltInventory(beltStack, player);
            if (beltSlot >= belt.getContainerSize()) return;
        }

        // Auto Return OFF preserves existing loans in separate hotbar slots.
        if (active.containsKey(target)) {
            target = -1;
            for (int i = 0; i < 9; i++) {
                if (!active.containsKey(i) && player.getInventory().getItem(i).isEmpty()) {
                    target = i;
                    break;
                }
            }
            if (target < 0) {
                for (int i = 0; i < 9; i++) {
                    if (!active.containsKey(i)) {
                        target = i;
                        break;
                    }
                }
            }
            if (target < 0) {
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                        "All hotbar slots are already holding borrowed belt items."), true);
                return;
            }
        }

        ItemStack utility = belt.getItem(beltSlot);
        if (utility.isEmpty() || !belt.canPlaceItem(beltSlot, utility)) return;
        ItemStack held = player.getInventory().getItem(target);
        if (held.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) return;
        if (held == beltStack) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "Select a different slot than the belt."), true);
            return;
        }

        // The permanent slot never keeps a displaced stack in the hidden loan
        // cache. Move it to the main inventory before borrowing the belt tool.
        if (usePermanentSlot && !held.isEmpty()) {
            if (!moveToMainInventory(player, held.copy(), target)) {
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                        "Permanent Tool Slot is full: make room in your inventory before switching tools."), true);
                return;
            }
            player.getInventory().setItem(target, ItemStack.EMPTY);
            held = ItemStack.EMPTY;
        }

        ItemStack cached = usePermanentSlot ? ItemStack.EMPTY : held.copy();
        if (!usePermanentSlot && !returnThisItem && !held.isEmpty()
                && moveToMainInventory(player, held.copy(), target)) {
            player.getInventory().setItem(target, ItemStack.EMPTY);
            cached = ItemStack.EMPTY;
        }

        ItemStack borrowed;
        if (!wholeStack && isBucketStack(utility) && utility.getCount() > 1) {
            borrowed = utility.split(1);
            belt.setItem(beltSlot, utility);
        } else {
            borrowed = utility.copy();
            belt.setItem(beltSlot, ItemStack.EMPTY);
        }
        String issuingBeltIdentity = ensureBeltIdentity(beltStack);
        String trackingId = UUID.randomUUID().toString();
        mark(borrowed, trackingId);
        player.getInventory().setItem(target, borrowed);
        player.getInventory().setSelectedSlot(target);
        active.put(target, new Selection(beltSlot, target, borrowed.getItem(), cached,
                automatic, trackingId, issuingBeltIdentity, false));
        com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                com.universalutilitybelt.NeoForgeBeltDebugLog.Level.SUCCESS, "Borrow",
                "BORROW item=" + borrowed.getHoverName().getString() + " trackingId=" + trackingId
                        + " beltIdentity=" + issuingBeltIdentity + " beltSlot=" + (beltSlot + 1)
                        + " hotbarSlot=" + (target + 1) + " automatic=" + automatic
                        + " autoReturn=" + NeoForgeNetwork.autoReturnEnabled(player, beltSlot)
                        + " cached=" + cached.getHoverName().getString());
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        save(player);
    }

    public static void depositHeld(ServerPlayer player) {
        int selected = player.getInventory().getSelectedSlot();
        ItemStack held = player.getInventory().getItem(selected);
        clearOrphanedBorrowedTracking(player, held);
        Selection selection = findSelection(player, held);
        if (selection == null) {
            Selection selectedLoan = ACTIVE.getOrDefault(player.getUUID(), Map.of()).get(selected);
            if (selectedLoan != null && repairBucket(player, selectedLoan, held)) selection = selectedLoan;
        }
        if (selection != null) {
            deactivate(player, selection);
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Tool returned to the belt."), true);
            return;
        }

        // Match Fabric: this key returns a borrowed tool; ordinary items are
        // deposited through the radial or inventory click transactions.
    }

    /** Deposit the carried cursor stack onto the exact belt item clicked in an inventory/container screen. */
    public static boolean depositCursorOntoBeltSlot(ServerPlayer player, int menuSlot, boolean all) {
        if (player.containerMenu == null || !player.containerMenu.stillValid(player)
                || menuSlot < 0 || menuSlot >= player.containerMenu.slots.size()) return false;
        var targetSlot = player.containerMenu.slots.get(menuSlot);
        if (targetSlot == null || !targetSlot.hasItem()) return false;
        ItemStack targetBelt = targetSlot.getItem();
        if (!(targetBelt.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)) return false;

        ItemStack carried = player.containerMenu.getCarried();
        clearOrphanedBorrowedTracking(player, carried);
        if (isBorrowedToolStack(carried)) {
            boolean returned = returnBorrowedToBelt(player, targetBelt, carried);
            player.containerMenu.broadcastChanges();
            return returned;
        }
        if (carried.isEmpty() || carried.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) return false;

        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(targetBelt, player);
        // Validate the item against the belt's current allow/deny rules before
        // considering merges; an already-present stack must not bypass DENIED.
        if (!belt.canPlaceItem(0, carried)) return false;
        int remaining = all ? carried.getCount() : 1;
        int movedTotal = 0;
        for (int i = 0; i < belt.getContainerSize() && remaining > 0; i++) {
            ItemStack existing = belt.getItem(i);
            if (!existing.isEmpty()) {
                if (!ItemStack.isSameItemSameComponents(existing, carried)) continue;
                int limit = Math.min(belt.getMaxStackSize(), existing.getMaxStackSize());
                int moved = Math.min(remaining, Math.max(0, limit - existing.getCount()));
                if (moved <= 0) continue;
                existing.grow(moved);
                belt.setItem(i, existing);
                remaining -= moved;
                movedTotal += moved;
            } else if (belt.canPlaceItem(i, carried)) {
                int moved = Math.min(remaining, Math.min(belt.getMaxStackSize(), carried.getMaxStackSize()));
                if (moved <= 0) continue;
                belt.setItem(i, carried.copyWithCount(moved));
                remaining -= moved;
                movedTotal += moved;
            }
        }
        if (movedTotal <= 0) return false;
        carried.shrink(movedTotal);
        player.containerMenu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
        targetSlot.setChanged();
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.SUCCESS, "InventoryDeposit",
                "CURSOR_DEPOSIT menuSlot=" + menuSlot + " beltSlot=" + targetSlot.getClass().getSimpleName()
                        + " moved=" + movedTotal + " remaining=" + remaining);
        return true;
    }

    public static boolean depositToBeltSlot(ServerPlayer player, int beltSlot) {
        if (beltSlot < 0 || beltSlot >= NeoForgeBeltInventory.SIZE) return false;

        int selectedSlot = player.getInventory().getSelectedSlot();
        ItemStack held = player.getInventory().getItem(selectedSlot);
        clearOrphanedBorrowedTracking(player, held);
        Selection selection = findSelection(player, held);
        if (selection == null) {
            Selection selected = ACTIVE.getOrDefault(player.getUUID(), Map.of()).get(selectedSlot);
            if (selected != null && repairBucket(player, selected, held)) selection = selected;
        }

        // Resolve the belt and its tier capacity before touching a pouch. The
        // radial UI can send any of the nine indices, but smaller belts expose
        // fewer slots; reject locked/out-of-tier indices safely.
        ItemStack beltStack = NeoForgeBeltMenu.findBeltStack(player);
        if (beltStack.isEmpty()) return false;
        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(beltStack, player);
        if (beltSlot >= belt.getContainerSize()) return false;

        // A borrowed item must always return through its loan record so its
        // displaced stack and original belt slot are restored correctly.
        if (selection != null) {
            deactivate(player, selection);
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "Returned to original belt slot " + (selection.beltSlot() + 1) + "."), true);
            return true;
        }

        if (held.isEmpty() || held.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) return false;

        // Do not let a compatible pre-existing stack bypass the current
        // item allow/deny rules when depositing through the radial menu.
        if (!belt.canPlaceItem(beltSlot, held)) return false;
        ItemStack existing = belt.getItem(beltSlot);
        int moved;
        if (existing.isEmpty()) {
            if (!belt.canPlaceItem(beltSlot, held)) return false;
            moved = Math.min(held.getCount(), Math.min(belt.getMaxStackSize(), held.getMaxStackSize()));
            if (moved <= 0) return false;
            belt.setItem(beltSlot, held.copyWithCount(moved));
        } else {
            // Match Fabric radial deposits: merge compatible stacks and allow
            // partial deposits instead of requiring an empty pouch.
            if (!ItemStack.isSameItemSameComponents(existing, held)) return false;
            int capacity = Math.min(belt.getMaxStackSize(), existing.getMaxStackSize()) - existing.getCount();
            moved = Math.min(held.getCount(), capacity);
            if (moved <= 0) return false;
            existing.grow(moved);
            belt.setItem(beltSlot, existing);
        }

        held.shrink(moved);
        player.getInventory().setItem(selectedSlot, held.isEmpty() ? ItemStack.EMPTY : held);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "Item deposited into belt slot " + (beltSlot + 1) + "."), true);
        return true;
    }

    /** Permanently swaps an occupied pouch with the selected hotbar slot. */
    public static void swapBeltSlot(ServerPlayer player, int beltSlot) {
        if (beltSlot < 0 || beltSlot >= NeoForgeBeltInventory.SIZE) return;
        int selected = player.getInventory().getSelectedSlot();
        ItemStack held = player.getInventory().getItem(selected);
        if (held.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) return;
        if (isMarked(held)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "Return the borrowed tool first (left-click it again)."), true);
            return;
        }
        if (ACTIVE.getOrDefault(player.getUUID(), Map.of()).containsKey(selected)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "That hotbar slot holds a borrowed belt tool. Pick another slot to swap."), true);
            return;
        }
        ItemStack beltStack = NeoForgeBeltMenu.findBeltStack(player);
        if (beltStack.isEmpty()) return;
        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(beltStack, player);
        if (beltSlot >= belt.getContainerSize()) return;
        ItemStack stored = belt.getItem(beltSlot);
        if (stored.isEmpty()) return;
        if (!held.isEmpty() && !belt.canPlaceItem(beltSlot, held)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "That item can't be stored in the belt."), true);
            return;
        }
        if (isMarked(stored)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "That pouch contains a borrowed tool. Return the loan before swapping it."), true);
            return;
        }
        ItemStack toHand = stored.copy();
        belt.setItem(beltSlot, held.copy());
        player.getInventory().setItem(selected, toHand);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "Swapped with belt slot " + (beltSlot + 1) + "."), true);
    }

    private static Selection findSelection(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return null;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        String id = data == null ? "" : data.copyTag().getString(TRACKING_KEY).orElse("");
        if (id.isEmpty()) return null;
        for (Selection s : ACTIVE.getOrDefault(player.getUUID(), Map.of()).values())
            if (id.equals(s.trackingId())) return s;
        for (Selection s : PENDING.getOrDefault(player.getUUID(), Map.of()).values())
            if (id.equals(s.trackingId())) return s;
        return null;
    }

    /** True when a stack still carries a borrowed-tool tracking marker. */
    public static boolean isBorrowedToolStack(ItemStack stack) {
        return isMarked(stack);
    }

    /**
     * Remove a stale loan marker only when this player has no active or pending
     * record for its tracking ID. Valid loans remain protected while displaced
     * or temporarily inaccessible.
     */
    public static boolean clearOrphanedBorrowedTracking(ServerPlayer player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty() || !isMarked(stack)) return false;
        String trackingId = debugTrackingId(stack);
        if (trackingId.isEmpty() || findSelection(player, stack) != null) return false;
        removeMark(stack);
        com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                com.universalutilitybelt.NeoForgeBeltDebugLog.Level.WARNING, "Return",
                "RECOVERED_ORPHANED_MARKER trackingId=" + trackingId
                        + " item=" + stack.getItem());
        return true;
    }

    private static void clearOrphanedBorrowedMarkers(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
            clearOrphanedBorrowedTracking(player, inventory.getItem(slot));
        if (player.containerMenu != null)
            clearOrphanedBorrowedTracking(player, player.containerMenu.getCarried());
    }

    /** Return a cursor-held loan through its original belt and pouch record. */
    /** Return a borrowed stack clicked with its issuing belt carried on the cursor. */
    public static boolean returnBorrowedToBelt(ServerPlayer player, ItemStack targetBelt, ItemStack borrowedStack) {
        if (player == null || targetBelt == null || targetBelt.isEmpty()
                || !(targetBelt.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)
                || borrowedStack == null || borrowedStack.isEmpty()) return false;
        Selection selection = findSelection(player, borrowedStack);
        if (selection == null) return false;
        String targetIdentity = beltIdentity(targetBelt);
        if (targetIdentity.isEmpty() || !targetIdentity.equals(selection.beltIdentity())) {
            com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                    com.universalutilitybelt.NeoForgeBeltDebugLog.Level.WARNING, "CursorReturn",
                    "BELT_CURSOR_RETURN_REJECTED trackingId=" + selection.trackingId()
                            + " targetIdentity=" + debugBeltIdentity(targetBelt)
                            + " issuingIdentity=" + selection.beltIdentity());
            return false;
        }
        deactivate(player, selection);
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "Returned to original belt slot " + (selection.beltSlot() + 1) + "."), true);
        return true;
    }

    public static boolean returnBorrowedCursor(ServerPlayer player, ItemStack cursor) {
        Selection selection = findSelection(player, cursor);
        if (selection == null) {
            com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                    com.universalutilitybelt.NeoForgeBeltDebugLog.Level.WARNING, "CursorReturn",
                    "CURSOR_RETURN_REJECTED trackingId=" + debugTrackingId(cursor)
                            + " carried=" + (cursor.isEmpty() ? "empty" : cursor.getHoverName().getString()));
            return false;
        }
        com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                com.universalutilitybelt.NeoForgeBeltDebugLog.Level.INFO, "CursorReturn",
                "CURSOR_RETURN trackingId=" + selection.trackingId() + " beltIdentity="
                        + selection.beltIdentity() + " pouch=" + (selection.beltSlot() + 1)
                        + " pending=" + selection.pending());
        deactivate(player, selection);
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "Returned to original belt slot " + (selection.beltSlot() + 1) + "."), true);
        return true;
    }

    /** Returns only the borrowed tool in the main hand. True once it has left the hand. */
    public static boolean recoverHeld(ServerPlayer player) {
        var data = player.getMainHandItem().get(DataComponents.CUSTOM_DATA);
        String id = data == null ? "" : data.copyTag().getString(TRACKING_KEY).orElse("");
        if (id.isEmpty()) return false;
        for (Selection s : new ArrayList<>(ACTIVE.getOrDefault(player.getUUID(), Map.of()).values())) {
            if (!id.equals(s.trackingId())) continue;
            if (NeoForgeNetwork.permanentSlotEnabled(player)
                    && s.hotbarSlot() == NeoForgeNetwork.permanentSlotIndex(player)) return false;
            deactivate(player, s);
            var after = player.getMainHandItem().get(DataComponents.CUSTOM_DATA);
            return after == null || !id.equals(after.copyTag().getString(TRACKING_KEY).orElse(""));
        }
        return false;
    }

    public static boolean recoverCached(ServerPlayer player) {
        Map<Integer, Selection> selections = ACTIVE.get(player.getUUID());
        if (selections == null || selections.isEmpty()) return false;
        boolean recovered = false;
        for (Selection s : new ArrayList<>(selections.values())) {
            if (NeoForgeNetwork.permanentSlotEnabled(player)
                    && s.hotbarSlot() == NeoForgeNetwork.permanentSlotIndex(player)) continue;
            deactivate(player, s);
            recovered = true;
        }
        return recovered;
    }

    public static void swapHotbar(ServerPlayer player, int hotbarSlot) {
        if (hotbarSlot < 0 || hotbarSlot >= 9) return;
        int selected = NeoForgeNetwork.permanentSlotEnabled(player)
                ? NeoForgeNetwork.permanentSlotIndex(player) : player.getInventory().getSelectedSlot();
        if (hotbarSlot == selected) return;
        ItemStack tool = player.getInventory().getItem(hotbarSlot);
        ItemStack held = player.getInventory().getItem(selected);
        Map<Integer, Selection> active = ACTIVE.getOrDefault(player.getUUID(), Map.of());
        // Return an automatic borrowed tool before placing the newly appropriate
        // hotbar tool into its working slot. This preserves the displaced stack.
        Selection automaticLoan = active.get(selected);
        if (automaticLoan != null && automaticLoan.automatic()) {
            deactivate(player, automaticLoan);
            held = player.getInventory().getItem(selected);
            active = ACTIVE.getOrDefault(player.getUUID(), Map.of());
        }
        if (tool.isEmpty() || isMarked(tool) || isMarked(held)
                || active.containsKey(hotbarSlot) || active.containsKey(selected)
                || held.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) return;
        player.getInventory().setItem(selected, tool);
        player.getInventory().setItem(hotbarSlot, held);
        if (NeoForgeNetwork.permanentSlotEnabled(player)) NeoForgeNetwork.selectHotbarSlot(player, selected);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }

    public static void swapInventory(ServerPlayer player, int inventorySlot) {
        if (inventorySlot < 9 || inventorySlot >= 36) return;
        int selected = NeoForgeNetwork.permanentSlotEnabled(player)
                ? NeoForgeNetwork.permanentSlotIndex(player) : player.getInventory().getSelectedSlot();
        ItemStack tool = player.getInventory().getItem(inventorySlot);
        ItemStack held = player.getInventory().getItem(selected);
        Map<Integer, Selection> active = ACTIVE.getOrDefault(player.getUUID(), Map.of());
        if (tool.isEmpty() || isMarked(tool) || isMarked(held) || active.containsKey(selected)
                || held.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) return;
        player.getInventory().setItem(selected, tool);
        player.getInventory().setItem(inventorySlot, held);
        if (NeoForgeNetwork.permanentSlotEnabled(player)) NeoForgeNetwork.selectHotbarSlot(player, selected);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }

    private static boolean isMarked(ItemStack stack) {
        if (stack.isEmpty()) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && !data.copyTag().getString(TRACKING_KEY).orElse("").isEmpty();
    }

    public static void configurePermanentSlot(ServerPlayer player, boolean enabled, int slot) {
        if (slot < 0 || slot >= 9) return;
        boolean oldEnabled = NeoForgeNetwork.permanentSlotEnabled(player);
        int oldSlot = NeoForgeNetwork.permanentSlotIndex(player);
        if (oldEnabled && (!enabled || oldSlot != slot)) {
            Selection active = ACTIVE.getOrDefault(player.getUUID(), Map.of()).get(oldSlot);
            if (active != null) deactivate(player, active);
        }
        if (enabled) {
            ItemStack occupying = player.getInventory().getItem(slot);
            Selection borrowed = ACTIVE.getOrDefault(player.getUUID(), Map.of()).get(slot);
            if (!occupying.isEmpty() && borrowed == null && !isToolStack(occupying)) {
                if (occupying.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem
                        || !moveToMainInventory(player, occupying.copy(), slot)) {
                    player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                            "Permanent Tool Slot not enabled: clear hotbar slot " + (slot + 1) + " or make room in your inventory."), true);
                    return;
                }
                player.getInventory().setItem(slot, ItemStack.EMPTY);
            }
        }
        NeoForgeNetwork.storePermanentSlot(player, enabled, slot);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        if (enabled && (!oldEnabled || oldSlot != slot))
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "Permanent Tool Slot enabled: hotbar slot " + (slot + 1) + "."), true);
    }

    private static boolean isToolStack(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(net.minecraft.tags.ItemTags.AXES)
                || stack.is(net.minecraft.tags.ItemTags.PICKAXES)
                || stack.is(net.minecraft.tags.ItemTags.SHOVELS)
                || stack.is(net.minecraft.tags.ItemTags.HOES)
                || stack.is(Items.SHEARS) || stack.is(Items.BRUSH));
    }

    /** Returns only tools borrowed by automatic block-tool selection. */
    public static void returnAutomaticTools(ServerPlayer player) {
        Map<Integer, Selection> selections = ACTIVE.get(player.getUUID());
        if (selections == null) return;
        for (Selection selection : new ArrayList<>(selections.values())) {
            if (selection.automatic()) deactivate(player, selection);
        }
    }

    public static void returnBorrowed(ServerPlayer player, boolean force) {
        Map<Integer, Selection> selections = ACTIVE.get(player.getUUID());
        if (selections == null) return;
        for (Selection selection : new ArrayList<>(selections.values())) {
            if (force || NeoForgeNetwork.autoReturnEnabled(player, selection.beltSlot())) deactivate(player, selection);
        }
    }

    /** Returns Auto Return-enabled loans when automatic tool mode is re-enabled. */
    public static void returnBorrowedOnHotbarFocusChange(ServerPlayer player) {
        Map<Integer, Selection> selections = ACTIVE.get(player.getUUID());
        if (selections != null) {
            for (Selection selection : new ArrayList<>(selections.values())) {
                boolean permanentSlot = NeoForgeNetwork.permanentSlotEnabled(player)
                        && selection.hotbarSlot() == NeoForgeNetwork.permanentSlotIndex(player);
                if (!permanentSlot && NeoForgeNetwork.autoReturnEnabled(player, selection.beltSlot()))
                    deactivate(player, selection);
            }
        }
        completePending(player);
    }

    public static void returnAll(ServerPlayer player) {
        if (player.containerMenu instanceof NeoForgeBeltMenu) player.closeContainer();
        Map<Integer, Selection> selections = ACTIVE.get(player.getUUID());
        if (selections != null) for (Selection s : new ArrayList<>(selections.values())) deactivate(player, s);
        completePending(player);
    }

    private static void deactivate(ServerPlayer player, Selection selection) {
        List<ItemStack> recovered = takeTracked(player, selection.trackingId());
        Map<Integer, Selection> selections = ACTIVE.get(player.getUUID());
        if (recovered.isEmpty()) {
            if (selections != null) {
                Selection current = selections.get(selection.hotbarSlot());
                if (current != null && current.trackingId().equals(selection.trackingId())) selections.remove(selection.hotbarSlot());
                if (selections.isEmpty()) ACTIVE.remove(player.getUUID());
            }
            restoreCached(player, selection.hotbarSlot(), selection.previousStack().copy());
            PENDING.computeIfAbsent(player.getUUID(), id -> new HashMap<>()).put(selection.trackingId(),
                    new Selection(selection.beltSlot(), selection.hotbarSlot(), selection.borrowedItem(),
                            ItemStack.EMPTY, selection.automatic(), selection.trackingId(), selection.beltIdentity(), true));
            com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                    com.universalutilitybelt.NeoForgeBeltDebugLog.Level.WARNING, "Loan",
                    "PENDING trackingId=" + selection.trackingId() + " beltIdentity=" + selection.beltIdentity()
                            + " pouch=" + (selection.beltSlot() + 1) + " hotbar=" + (selection.hotbarSlot() + 1)
                            + " reason=tracked_stack_not_accessible");
            save(player);
            return;
        }

        restoreCached(player, selection.hotbarSlot(), selection.previousStack().copy());
        for (ItemStack stack : recovered) returnToBelt(player, selection, stack);
        if (selections != null) {
            Selection current = selections.get(selection.hotbarSlot());
            if (current != null && current.trackingId().equals(selection.trackingId())) selections.remove(selection.hotbarSlot());
            if (selections.isEmpty()) ACTIVE.remove(player.getUUID());
        }
        Map<String, Selection> pending = PENDING.get(player.getUUID());
        if (pending != null) {
            pending.remove(selection.trackingId());
            if (pending.isEmpty()) PENDING.remove(player.getUUID());
        }
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        save(player);
    }

    private static void returnToBelt(ServerPlayer player, Selection selection, ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemStack beltStack = selection.beltIdentity().isEmpty()
                ? NeoForgeBeltMenu.findBeltStack(player)
                : findCarriedBelt(player, selection.beltIdentity());
        boolean beltIdentityMatch = !selection.beltIdentity().isEmpty() && !beltStack.isEmpty()
                && selection.beltIdentity().equals(beltIdentity(beltStack));
        com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                com.universalutilitybelt.NeoForgeBeltDebugLog.Level.INFO, "Return",
                "RETURN_ATTEMPT item=" + stack.getHoverName().getString() + " trackingId="
                        + selection.trackingId() + " beltIdentity=" + selection.beltIdentity()
                        + " beltFound=" + !beltStack.isEmpty() + " beltUUIDMatch=" + beltIdentityMatch
                        + " pouch=" + (selection.beltSlot() + 1) + " pending=" + selection.pending());
        if (beltStack.isEmpty()) {
            com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                    com.universalutilitybelt.NeoForgeBeltDebugLog.Level.ERROR, "Return",
                    "RETURN_FALLBACK reason=issuing_belt_not_found trackingId=" + selection.trackingId()
                            + " beltIdentity=" + selection.beltIdentity());
            giveOrDrop(player, stack);
            return;
        }
        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(beltStack, player);
        if (!belt.canPlaceItem(selection.beltSlot(), stack)) {
            com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                    com.universalutilitybelt.NeoForgeBeltDebugLog.Level.WARNING, "Return",
                    "RETURN_FALLBACK reason=pouch_rejects_item trackingId=" + selection.trackingId()
                            + " pouch=" + (selection.beltSlot() + 1) + " beltUUIDMatch=" + beltIdentityMatch);
            giveOrDrop(player, stack);
            return;
        }

        if (isBucketStack(stack)) {
            for (int i = 0; i < belt.getContainerSize() && !stack.isEmpty(); i++) {
                ItemStack target = belt.getItem(i).copy();
                if (!target.isEmpty() && isBucketStack(target) && ItemStack.isSameItemSameComponents(target, stack)) {
                    int moved = Math.min(target.getMaxStackSize() - target.getCount(), stack.getCount());
                    if (moved > 0) { target.grow(moved); stack.shrink(moved); belt.setItem(i, target); }
                }
            }
        }
        if (!stack.isEmpty()) {
            ItemStack original = belt.getItem(selection.beltSlot()).copy();
            if (original.isEmpty()) {
                belt.setItem(selection.beltSlot(), stack.copy());
                stack = ItemStack.EMPTY;
            } else if (ItemStack.isSameItemSameComponents(original, stack)) {
                int moved = Math.min(original.getMaxStackSize() - original.getCount(), stack.getCount());
                if (moved > 0) { original.grow(moved); stack.shrink(moved); belt.setItem(selection.beltSlot(), original); }
            } else if (!isBucketStack(original) && moveToMainInventory(player, original.copy(), -1)) {
                belt.setItem(selection.beltSlot(), stack.copy());
                stack = ItemStack.EMPTY;
            }
        }
        for (int i = 0; i < belt.getContainerSize() && !stack.isEmpty(); i++) {
            if (i == selection.beltSlot()) continue;
            ItemStack target = belt.getItem(i).copy();
            if (!target.isEmpty() && ItemStack.isSameItemSameComponents(target, stack)) {
                int moved = Math.min(target.getMaxStackSize() - target.getCount(), stack.getCount());
                if (moved > 0) { target.grow(moved); stack.shrink(moved); belt.setItem(i, target); }
            }
        }
        for (int i = 0; i < belt.getContainerSize() && !stack.isEmpty(); i++) {
            if (i != selection.beltSlot() && belt.getItem(i).isEmpty()) {
                int moved = Math.min(stack.getCount(), stack.getMaxStackSize());
                belt.setItem(i, stack.copyWithCount(moved));
                stack.shrink(moved);
            }
        }
        boolean storedInBelt = stack.isEmpty();
        giveOrDrop(player, stack);
        com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                storedInBelt ? com.universalutilitybelt.NeoForgeBeltDebugLog.Level.SUCCESS
                        : com.universalutilitybelt.NeoForgeBeltDebugLog.Level.WARNING,
                "Return", "RETURN_COMPLETE trackingId=" + selection.trackingId()
                        + " beltUUIDMatch=" + beltIdentityMatch + " storedInBelt=" + storedInBelt
                        + " remainingAfterFallback=" + stack.getCount());
    }

    private static boolean moveToMainInventory(ServerPlayer player, ItemStack stack, int protectedSlot) {
        if (stack.isEmpty()) return true;
        var inventory = player.getInventory();
        for (int slot = 9; slot < 36; slot++) {
            ItemStack target = inventory.getItem(slot);
            if (target.isEmpty() && stack.getCount() <= stack.getMaxStackSize()) {
                inventory.setItem(slot, stack.copy()); inventory.setChanged(); return true;
            }
            if (!target.isEmpty() && ItemStack.isSameItemSameComponents(target, stack)
                    && target.getMaxStackSize() - target.getCount() >= stack.getCount()) {
                target.grow(stack.getCount()); inventory.setChanged(); return true;
            }
        }
        for (int slot = 0; slot < 9; slot++) {
            if (slot == protectedSlot || ACTIVE.getOrDefault(player.getUUID(), Map.of()).containsKey(slot)) continue;
            if (inventory.getItem(slot).isEmpty() && stack.getCount() <= stack.getMaxStackSize()) {
                inventory.setItem(slot, stack.copy()); inventory.setChanged(); return true;
            }
        }
        return false;
    }

    private static void restoreCached(ServerPlayer player, int preferredSlot, ItemStack stack) {
        if (stack.isEmpty()) return;
        var inv = player.getInventory();
        if (preferredSlot >= 0 && preferredSlot < inv.getContainerSize() && inv.getItem(preferredSlot).isEmpty()) {
            int moved = Math.min(stack.getCount(), stack.getMaxStackSize());
            inv.setItem(preferredSlot, stack.copyWithCount(moved)); stack.shrink(moved);
        }
        for (int slot = 0; slot < inv.getContainerSize() && !stack.isEmpty(); slot++) {
            if (slot == preferredSlot) continue;
            ItemStack target = inv.getItem(slot);
            if (target.isEmpty() || !ItemStack.isSameItemSameComponents(target, stack)) continue;
            int moved = Math.min(target.getMaxStackSize() - target.getCount(), stack.getCount());
            if (moved > 0) { target.grow(moved); stack.shrink(moved); }
        }
        giveOrDrop(player, stack);
        inv.setChanged();
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return;
        player.getInventory().add(stack);
        if (!stack.isEmpty()) player.level().addFreshEntity(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack.copy()));
    }

    private static List<ItemStack> takeTracked(ServerPlayer player, String id) {
        List<ItemStack> found = new ArrayList<>();
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!hasId(stack, id)) continue;
            ItemStack clean = stack.copy();
            removeMark(clean);
            found.add(clean);
            inventory.setItem(i, ItemStack.EMPTY);
        }
        ItemStack carried = player.containerMenu.getCarried();
        if (hasId(carried, id)) {
            ItemStack clean = carried.copy();
            removeMark(clean);
            found.add(clean);
            player.containerMenu.setCarried(ItemStack.EMPTY);
        }
        inventory.setChanged();
        player.containerMenu.broadcastChanges();
        return found;
    }

    private static boolean hasAccessible(ServerPlayer player, String id) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
            if (hasId(player.getInventory().getItem(i), id)) return true;
        return hasId(player.containerMenu.getCarried(), id);
    }

    private static void completePending(ServerPlayer player) {
        Map<String, Selection> pending = PENDING.get(player.getUUID());
        if (pending == null) return;
        for (Selection selection : new ArrayList<>(pending.values()))
            if (hasAccessible(player, selection.trackingId())) deactivate(player, selection);
    }

    public static void tick(ServerPlayer player) {
        Map<Integer, Selection> selections = ACTIVE.get(player.getUUID());
        if (selections != null) {
            for (Selection selection : new ArrayList<>(selections.values())) {
                if (hasId(player.containerMenu.getCarried(), selection.trackingId())) continue;
                ItemStack current = player.getInventory().getItem(selection.hotbarSlot());
                boolean tracked = hasId(current, selection.trackingId());
                boolean transformedBucket = !tracked && repairBucket(player, selection, current);
                if (transformedBucket) tracked = true;
                boolean permanentSlot = NeoForgeNetwork.permanentSlotEnabled(player)
                        && NeoForgeNetwork.permanentSlotIndex(player) == selection.hotbarSlot();
                if (transformedBucket && !permanentSlot && NeoForgeNetwork.autoReturnEnabled(player, selection.beltSlot())) {
                    deactivate(player, selection);
                    continue;
                }
                if (player.getInventory().getSelectedSlot() != selection.hotbarSlot()
                        && !permanentSlot && NeoForgeNetwork.autoReturnEnabled(player, selection.beltSlot())) {
                    deactivate(player, selection);
                    continue;
                }
                if (!tracked && !hasAccessible(player, selection.trackingId())) {
                    deactivate(player, selection);
                    continue;
                }
                if (!tracked && NeoForgeNetwork.autoReturnEnabled(player, selection.beltSlot())) deactivate(player, selection);
            }
        }
        completePending(player);
        clearOrphanedBorrowedMarkers(player);
    }

    private static boolean repairBucket(ServerPlayer player, Selection selection, ItemStack current) {
        if (current.isEmpty() || !isBucketItem(selection.borrowedItem())
                || !expectedBucketTransformation(selection.borrowedItem(), current.getItem())) return false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
            if (i != selection.hotbarSlot() && hasId(player.getInventory().getItem(i), selection.trackingId())) return false;
        if (hasId(player.containerMenu.getCarried(), selection.trackingId())) return false;
        mark(current, selection.trackingId());
        if (!NeoForgeNetwork.permanentSlotEnabled(player)
                && NeoForgeNetwork.autoReturnEnabled(player, selection.beltSlot())) deactivate(player, selection);
        return true;
    }

    private static boolean expectedBucketTransformation(Item borrowed, Item current) {
        if (borrowed != Items.BUCKET && isBucketItem(borrowed)) return current == Items.BUCKET;
        return borrowed == Items.BUCKET && isFilledVanillaBucket(current);
    }

    private static boolean isFilledVanillaBucket(Item item) {
        return item == Items.WATER_BUCKET || item == Items.LAVA_BUCKET || item == Items.MILK_BUCKET
                || item == Items.POWDER_SNOW_BUCKET || item == Items.COD_BUCKET || item == Items.SALMON_BUCKET
                || item == Items.PUFFERFISH_BUCKET || item == Items.TROPICAL_FISH_BUCKET
                || item == Items.AXOLOTL_BUCKET || item == Items.TADPOLE_BUCKET;
    }

    private static boolean isBucketItem(Item item) {
        return item instanceof BucketItem || item == Items.MILK_BUCKET || item == Items.POWDER_SNOW_BUCKET;
    }

    private static boolean isBucketStack(ItemStack stack) { return !stack.isEmpty() && isBucketItem(stack.getItem()); }

    private static final String BELT_IDENTITY_KEY = "universalutilitybelt_belt_id";

    private static String beltIdentity(ItemStack belt) {
        if (belt == null || belt.isEmpty()
                || !(belt.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)) return "";
        CustomData data = belt.get(DataComponents.CUSTOM_DATA);
        return data == null ? "" : data.copyTag().getString(BELT_IDENTITY_KEY).orElse("");
    }

    public static String debugBeltIdentity(ItemStack belt) {
        return shortId(beltIdentity(belt));
    }

    public static String debugTrackingId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? "" : data.copyTag().getString(TRACKING_KEY).orElse("");
    }

    public static String debugLoanSummary(UUID playerId) {
        List<String> loans = new ArrayList<>();
        ACTIVE.getOrDefault(playerId, Map.of()).values().forEach(selection ->
                loans.add("ACTIVE id=" + shortId(selection.trackingId()) + " hotbar="
                        + (selection.hotbarSlot() + 1) + " pouch=" + (selection.beltSlot() + 1)
                        + " belt=" + shortId(selection.beltIdentity())));
        PENDING.getOrDefault(playerId, Map.of()).values().forEach(selection ->
                loans.add("PENDING id=" + shortId(selection.trackingId()) + " hotbar="
                        + (selection.hotbarSlot() + 1) + " pouch=" + (selection.beltSlot() + 1)
                        + " belt=" + shortId(selection.beltIdentity())));
        return loans.isEmpty() ? "none" : String.join(" | ", loans);
    }

    public static String debugLoanCounts(UUID playerId) {
        return "active=" + ACTIVE.getOrDefault(playerId, Map.of()).size()
                + " pending=" + PENDING.getOrDefault(playerId, Map.of()).size();
    }

    public static String debugLoanState(UUID playerId, ItemStack trackedStack, ItemStack currentBeltStack) {
        String id = debugTrackingId(trackedStack);
        if (id.isEmpty()) return "none";
        Selection found = null;
        for (Selection selection : ACTIVE.getOrDefault(playerId, Map.of()).values()) {
            if (selection.trackingId().equals(id)) { found = selection; break; }
        }
        if (found == null) {
            for (Selection selection : PENDING.getOrDefault(playerId, Map.of()).values()) {
                if (selection.trackingId().equals(id)) { found = selection; break; }
            }
        }
        if (found == null) return "ORPHAN id=" + shortId(id);
        String issuing = found.beltIdentity();
        String current = beltIdentity(currentBeltStack);
        String match = issuing.isEmpty() ? "unknown" : issuing.equals(current) ? "yes" : "no";
        return (found.pending() ? "PENDING" : "ACTIVE") + " id=" + shortId(id)
                + " pouch=" + (found.beltSlot() + 1) + " hotbar=" + (found.hotbarSlot() + 1)
                + " beltUUIDMatch=" + match;
    }

    private static String shortId(String id) {
        if (id == null || id.isEmpty()) return "none";
        return id.length() <= 8 ? id : id.substring(0, 8);
    }

    private static String ensureBeltIdentity(ItemStack belt) {
        String identity = beltIdentity(belt);
        if (!identity.isEmpty()) return identity;
        identity = UUID.randomUUID().toString();
        final String assigned = identity;
        CustomData.update(DataComponents.CUSTOM_DATA, belt, tag -> tag.putString(BELT_IDENTITY_KEY, assigned));
        return identity;
    }

    /** Find the issuing belt after it moves between accessory, inventory, and cursor. */
    private static ItemStack findCarriedBelt(ServerPlayer player, String identity) {
        if (identity == null || identity.isEmpty()) return ItemStack.EMPTY;
        ItemStack found = ItemStack.EMPTY;
        ItemStack cursor = player.containerMenu == null ? ItemStack.EMPTY : player.containerMenu.getCarried();
        if (beltIdentity(cursor).equals(identity)) found = cursor;
        var attachment = TrinketsApi.getAttachment(player);
        if (attachment != null) {
            TrinketInventory slot = attachment.getInventory("legs/belt");
            if (slot != null && slot.getContainerSize() > 0) {
                ItemStack equipped = slot.getItem(0);
                if (beltIdentity(equipped).equals(identity)) {
                    if (!found.isEmpty() && found != equipped) return ItemStack.EMPTY;
                    found = equipped;
                }
            }
        }
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack candidate = inventory.getItem(i);
            if (!beltIdentity(candidate).equals(identity)) continue;
            if (!found.isEmpty() && found != candidate) return ItemStack.EMPTY;
            found = candidate;
        }
        return found;
    }

    private static void mark(ItemStack stack, String id) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(TRACKING_KEY, id));
    }
    private static boolean hasId(ItemStack stack, String id) {
        if (stack.isEmpty()) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && id.equals(data.copyTag().getString(TRACKING_KEY).orElse(""));
    }
    private static void removeMark(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(TRACKING_KEY));
    }

    public static void routePickup(ServerPlayer player, ItemStack pickup) {
        if (pickup == null || pickup.isEmpty()) return;
        boolean changed = false;
        Map<Integer, Selection> active = ACTIVE.getOrDefault(player.getUUID(), Map.of());
        for (Selection selection : new ArrayList<>(active.values())) {
            if (pickup.isEmpty()) break;
            ItemStack cached = selection.previousStack().copy();
            if (cached.isEmpty() || !ItemStack.isSameItemSameComponents(pickup, cached)
                    || cached.getCount() >= cached.getMaxStackSize()) continue;
            int moved = Math.min(cached.getMaxStackSize() - cached.getCount(), pickup.getCount());
            if (moved <= 0) continue;
            cached.grow(moved); pickup.shrink(moved);
            active.put(selection.hotbarSlot(), new Selection(selection.beltSlot(), selection.hotbarSlot(),
                    selection.borrowedItem(), cached, selection.automatic(), selection.trackingId(), selection.beltIdentity(), false));
            changed = true;
        }
        Map<String, Selection> pending = PENDING.get(player.getUUID());
        if (pending != null) for (Selection selection : new ArrayList<>(pending.values())) {
            if (pickup.isEmpty()) break;
            ItemStack cached = selection.previousStack().copy();
            if (cached.isEmpty() || !ItemStack.isSameItemSameComponents(pickup, cached)
                    || cached.getCount() >= cached.getMaxStackSize()) continue;
            int moved = Math.min(cached.getMaxStackSize() - cached.getCount(), pickup.getCount());
            if (moved <= 0) continue;
            cached.grow(moved); pickup.shrink(moved);
            pending.put(selection.trackingId(), new Selection(selection.beltSlot(), selection.hotbarSlot(),
                    selection.borrowedItem(), cached, selection.automatic(), selection.trackingId(), selection.beltIdentity(), true));
            changed = true;
        }
        if (changed) { player.getInventory().setChanged(); save(player); }
    }

    public static void onPickup(ItemEntityPickupEvent.Pre event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        // Pre fires before the normal pickup rules, so leave delayed or refused items alone.
        if (event.canPickup().isFalse() || event.getItemEntity().hasPickUpDelay()) return;
        ItemStack pickup = event.getItemEntity().getItem();
        routePickup(player, pickup);
        if (pickup.isEmpty()) {
            event.setCanPickup(net.minecraft.util.TriState.FALSE);
            event.getItemEntity().discard();
        }
    }
}
