package com.universalutilitybelt.inventory;

import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Authoritative, server-side belt deposit transactions shared by all input paths. */
public final class BeltDeposit {
    private BeltDeposit() {}

    /** True if the belt item could take at least part of the carried stack. */
    public static boolean canDeposit(ItemStack beltStack, ItemStack carried) {
        if (carried.isEmpty() || carried.getItem() instanceof UtilityBeltItem
                || UniversalUtilityBelt.isBorrowedToolStack(carried)) return false;
        if (beltStack.isEmpty() || !(beltStack.getItem() instanceof UtilityBeltItem) || beltStack.getCount() != 1) return false;
        BeltInventory belt = new BeltInventory(beltStack);
        if (!belt.canPlaceItem(0, carried)) return false;
        for (int i = 0; i < belt.getContainerSize(); i++) {
            ItemStack existing = belt.getItem(i);
            if (existing.isEmpty()) return true;
            if (ItemStack.isSameItemSameComponents(existing, carried)
                    && existing.getCount() < Math.min(belt.getMaxStackSize(), existing.getMaxStackSize())) return true;
        }
        return false;
    }

    /**
     * Calculate against a fresh snapshot, commit the destination once, and only
     * then decrement the source. A failed destination write can never consume
     * the player's source stack.
     */
    public static int deposit(ItemStack beltStack, Runnable changed, ItemStack source) {
        if (source.isEmpty() || source.getItem() instanceof UtilityBeltItem
                || UniversalUtilityBelt.isBorrowedToolStack(source) || beltStack.isEmpty() || !(beltStack.getItem() instanceof UtilityBeltItem)
                || beltStack.getCount() != 1) return 0;

        BeltInventory belt = new BeltInventory(beltStack, changed);
        if (!belt.canPlaceItem(0, source)) return 0;
        ItemStack working = source.copy();
        int movedTotal = 0;
        int lastInsertedSlot = -1;

        for (int i = 0; i < belt.getContainerSize() && !working.isEmpty(); i++) {
            ItemStack existing = belt.getItem(i);
            if (existing.isEmpty() || !ItemStack.isSameItemSameComponents(existing, working)) continue;
            int moved = Math.min(working.getCount(),
                    Math.min(belt.getMaxStackSize(), existing.getMaxStackSize()) - existing.getCount());
            if (moved <= 0) continue;
            existing.grow(moved);
            working.shrink(moved);
            movedTotal += moved;
            lastInsertedSlot = i;
        }

        for (int i = 0; i < belt.getContainerSize() && !working.isEmpty(); i++) {
            if (!belt.getItem(i).isEmpty() || !belt.canPlaceItem(i, working)) continue;
            int moved = Math.min(working.getCount(), Math.min(belt.getMaxStackSize(), working.getMaxStackSize()));
            ItemStack inserted = working.copy();
            inserted.setCount(moved);
            belt.getItems().set(i, inserted);
            working.shrink(moved);
            movedTotal += moved;
            lastInsertedSlot = i;
        }

        if (movedTotal <= 0) return 0;
        belt.setChanged();
        if (lastInsertedSlot >= 0) {
            final int trackedSlot = lastInsertedSlot;
            net.minecraft.world.item.component.CustomData.update(
                    net.minecraft.core.component.DataComponents.CUSTOM_DATA, belt.getOwnerStack(),
                    tag -> tag.putInt(UtilityBeltItem.LAST_INSERTED_SLOT_KEY, trackedSlot));
        }
        source.shrink(movedTotal);
        return movedTotal;
    }

    /** True when this exact pouch can accept at least part of the source stack. */
    public static boolean canDepositIntoSlot(ItemStack beltStack, int beltSlot, ItemStack source) {
        if (source.isEmpty() || source.getItem() instanceof UtilityBeltItem
                || UniversalUtilityBelt.isBorrowedToolStack(source) || beltStack.isEmpty() || !(beltStack.getItem() instanceof UtilityBeltItem)
                || beltStack.getCount() != 1) return false;
        BeltInventory belt = new BeltInventory(beltStack);
        if (beltSlot < 0 || beltSlot >= belt.getContainerSize()
                || !belt.canPlaceItem(beltSlot, source)) return false;
        ItemStack existing = belt.getItem(beltSlot);
        if (existing.isEmpty()) return true;
        return ItemStack.isSameItemSameComponents(existing, source)
                && existing.getCount() < Math.min(belt.getMaxStackSize(), existing.getMaxStackSize());
    }

    /** Radial-menu transfer into one specific pouch, merging compatible stacks. */
    public static int depositIntoSlot(ItemStack beltStack, int beltSlot, Runnable changed, ItemStack source) {
        if (!canDepositIntoSlot(beltStack, beltSlot, source)) return 0;

        BeltInventory belt = new BeltInventory(beltStack, changed);
        ItemStack existing = belt.getItem(beltSlot);
        int capacity = existing.isEmpty()
                ? Math.min(belt.getMaxStackSize(), source.getMaxStackSize())
                : Math.min(belt.getMaxStackSize(), existing.getMaxStackSize()) - existing.getCount();
        int moved = Math.min(source.getCount(), capacity);
        if (moved <= 0) return 0;

        ItemStack updated = existing.isEmpty() ? source.copy() : existing.copy();
        if (existing.isEmpty()) updated.setCount(moved);
        else updated.grow(moved);

        // setItem persists the component and updates last-inserted tracking.
        belt.setItem(beltSlot, updated);
        source.shrink(moved);
        return moved;
    }

    /** Server side of DepositOntoBeltPayload. */
    public static int handle(ServerPlayer player, int containerId, int slotIndex, boolean takeWholeStack) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu.containerId != containerId || !menu.stillValid(player)) {
            UniversalUtilityBelt.LOGGER.warn("[Belt/ReturnDiag] deposit_reject reason=menu_invalid requestedContainer={} actualContainer={} stillValid={}",
                    containerId, menu.containerId, menu.stillValid(player));
            return 0;
        }
        if (slotIndex < 0 || slotIndex >= menu.slots.size()) {
            UniversalUtilityBelt.LOGGER.warn("[Belt/ReturnDiag] deposit_reject reason=slot_index_out_of_range slot={} slotCount={}",
                    slotIndex, menu.slots.size());
            return 0;
        }
        Slot slot = menu.slots.get(slotIndex);
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty()) {
            UniversalUtilityBelt.LOGGER.warn("[Belt/ReturnDiag] deposit_reject reason=empty_cursor slot={}", slotIndex);
            return 0;
        }

        // Returning a tracked loan does not remove or take the clicked belt
        // from its slot. Handle this before mayPickup: accessory/equipment
        // slots can reject pickup even though they are valid return targets.
        // The server helper independently verifies the original belt identity,
        // active loan ID, and that the borrowed stack is still accessible.
        if (UniversalUtilityBelt.isBorrowedToolStack(carried)) {
            ItemStack target = slot.getItem();
            if (target.isEmpty() || !(target.getItem() instanceof UtilityBeltItem)) {
                UniversalUtilityBelt.LOGGER.warn("[Belt/ReturnDiag] deposit_reject reason=target_not_belt slot={} targetItem={} cursorItem={}",
                        slotIndex, target.isEmpty() ? "empty" : target.getItem(), carried.getItem());
                menu.broadcastChanges();
                return 0;
            }
            String path = "deposit_payload slot=" + slotIndex + " slotClass=" + slot.getClass().getName();
            UniversalUtilityBelt.LOGGER.info("[Belt/ReturnDiag] deposit_attempt slot={} slotClass={} targetItem={} targetUuid={} cursorItem={} trackingPresent={}",
                    slotIndex, slot.getClass().getName(), target.getItem(),
                    UniversalUtilityBelt.describeBeltIdentityForDiagnostics(target), carried.getItem(),
                    UniversalUtilityBelt.isBorrowedToolStack(carried));
            boolean returned = UniversalUtilityBelt.tryReturnBorrowedTool(player, target, carried, path);
            UniversalUtilityBelt.LOGGER.info("[Belt/ReturnDiag] deposit_path result={} slot={} targetUuid={} cursorTrackingPresent={}",
                    returned ? "SUCCESS" : "REJECTED", slotIndex,
                    target.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA),
                    UniversalUtilityBelt.isBorrowedToolStack(carried));
            if (returned) return 1;

            // If no active or pending record owns this marker, it is stale.
            // Clear it and continue through the normal deposit transaction.
            if (!UniversalUtilityBelt.clearOrphanedBorrowedTracking(player, carried)) {
                menu.broadcastChanges();
                return 0;
            }
        }

        if (!slot.mayPickup(player)) return 0;

        int moved;
        if (takeWholeStack) {
            moved = deposit(slot.getItem(), slot::setChanged, carried);
        } else {
            ItemStack one = carried.copy();
            one.setCount(1);
            moved = deposit(slot.getItem(), slot::setChanged, one);
            if (moved > 0) carried.shrink(moved);
        }
        if (moved <= 0) return 0;
        menu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
        slot.setChanged();
        menu.broadcastChanges();
        return moved;
    }

    /** Server side of StoreFromSlotPayload: cursor holds the belt; clicked slot holds the source. */
    public static int handleFromSlot(ServerPlayer player, int containerId, int slotIndex, boolean takeWholeStack) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu.containerId != containerId || !menu.stillValid(player)) return 0;
        if (slotIndex < 0 || slotIndex >= menu.slots.size()) return 0;
        Slot slot = menu.slots.get(slotIndex);
        if (!slot.mayPickup(player)) return 0;

        ItemStack beltOnCursor = menu.getCarried();
        if (beltOnCursor.isEmpty() || !(beltOnCursor.getItem() instanceof UtilityBeltItem)
                || beltOnCursor.getCount() != 1) return 0;

        // When the cursor belt is also this menu's owner, its pouch slots are
        // views of that same component. Depositing one into itself would commit
        // a fresh snapshot, then persist the stale menu snapshot over it.
        if (menu instanceof BeltContainer beltMenu
                && beltOnCursor == beltMenu.getBeltInventory().getOwnerStack()
                && slotIndex < beltMenu.getBeltInventory().getContainerSize()) return 0;

        ItemStack source = slot.getItem();
        if (source.isEmpty()) return 0;
        if (UniversalUtilityBelt.isBorrowedToolStack(source)) {
            if (UniversalUtilityBelt.tryReturnBorrowedTool(player, beltOnCursor, source, "store_from_slot")) return 1;
            if (!UniversalUtilityBelt.clearOrphanedBorrowedTracking(player, source)) return 0;
        }
        int moved;
        if (takeWholeStack) {
            moved = deposit(beltOnCursor, () -> {}, source);
        } else {
            ItemStack one = source.copy();
            one.setCount(1);
            moved = deposit(beltOnCursor, () -> {}, one);
            if (moved > 0) source.shrink(moved);
        }
        if (moved <= 0) return 0;

        menu.setCarried(beltOnCursor);
        if (source.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        menu.broadcastChanges();
        return moved;
    }
}
