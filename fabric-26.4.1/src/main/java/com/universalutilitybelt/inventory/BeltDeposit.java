package com.universalutilitybelt.inventory;

import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Shared logic for dropping the cursor stack onto a belt item that sits in any slot
 * (player inventory, chest, equipped belt slot, ...). The client uses {@link #canDeposit}
 * to decide whether to show the "+" hint and intercept the click; the server repeats every
 * check in {@link #handle} because the client view can be stale or forged.
 */
public final class BeltDeposit {
    private BeltDeposit() {}

    /** True if the belt item could take at least part of the carried stack. */
    public static boolean canDeposit(ItemStack beltStack, ItemStack carried) {
        if (carried.isEmpty() || carried.getItem() instanceof UtilityBeltItem) return false;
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
     * Moves as much of {@code carried} as fits into the belt (merging first).
     * Work against one fresh snapshot and commit the container component once,
     * after the complete transfer has been calculated. This avoids repeatedly
     * publishing partially-mutated snapshots during a single click transaction.
     */
    public static int deposit(ItemStack beltStack, Runnable changed, ItemStack carried) {
        if (carried.isEmpty() || carried.getItem() instanceof UtilityBeltItem
                || beltStack.isEmpty() || !(beltStack.getItem() instanceof UtilityBeltItem)
                || beltStack.getCount() != 1) return 0;

        BeltInventory belt = new BeltInventory(beltStack, changed);
        if (!belt.canPlaceItem(0, carried)) return 0;

        int total = 0;
        for (int i = 0; i < belt.getContainerSize() && !carried.isEmpty(); i++) {
            ItemStack existing = belt.getItem(i);
            if (existing.isEmpty() || !ItemStack.isSameItemSameComponents(existing, carried)) continue;
            int moved = Math.min(carried.getCount(),
                    Math.min(belt.getMaxStackSize(), existing.getMaxStackSize()) - existing.getCount());
            if (moved <= 0) continue;
            existing.grow(moved);
            carried.shrink(moved);
            total += moved;
        }
        for (int i = 0; i < belt.getContainerSize() && !carried.isEmpty(); i++) {
            if (!belt.getItem(i).isEmpty() || !belt.canPlaceItem(i, carried)) continue;
            int moved = Math.min(carried.getCount(), Math.min(belt.getMaxStackSize(), carried.getMaxStackSize()));
            ItemStack inserted = carried.copy();
            inserted.setCount(moved);
            belt.getItems().set(i, inserted);
            carried.shrink(moved);
            total += moved;
        }
        if (total > 0) belt.setChanged();
        return total;
    }

    /**
     * Radial-menu transfer into one specific empty pouch. The source is only
     * reduced after the new belt contents have been committed successfully.
     */
    public static int depositIntoSlot(ItemStack beltStack, int beltSlot, Runnable changed, ItemStack source) {
        if (source.isEmpty() || source.getItem() instanceof UtilityBeltItem
                || beltStack.isEmpty() || !(beltStack.getItem() instanceof UtilityBeltItem)
                || beltStack.getCount() != 1) return 0;

        BeltInventory belt = new BeltInventory(beltStack, changed);
        if (beltSlot < 0 || beltSlot >= belt.getContainerSize()
                || !belt.getItem(beltSlot).isEmpty()
                || !belt.canPlaceItem(beltSlot, source)) return 0;

        int moved = Math.min(source.getCount(),
                Math.min(belt.getMaxStackSize(), source.getMaxStackSize()));
        if (moved <= 0) return 0;

        ItemStack inserted = source.copy();
        inserted.setCount(moved);
        belt.getItems().set(beltSlot, inserted);
        belt.setChanged();
        source.shrink(moved);
        return moved;
    }

    /** Server side of {@code DepositOntoBeltPayload}. */
    public static void handle(ServerPlayer player, int containerId, int slotIndex, boolean takeWholeStack) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu.containerId != containerId || !menu.stillValid(player)) return;
        if (slotIndex < 0 || slotIndex >= menu.slots.size()) return;
        Slot slot = menu.slots.get(slotIndex);
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty()) return;

        int moved;
        if (takeWholeStack) {
            moved = deposit(slot.getItem(), slot::setChanged, carried);
        } else {
            // Bundle-style right-click: offer exactly one item to the belt.
            ItemStack one = carried.copy();
            one.setCount(1);
            moved = deposit(slot.getItem(), slot::setChanged, one);
            if (moved > 0) carried.shrink(moved);
        }
        if (moved <= 0) return;
        menu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
        slot.setChanged();
        menu.broadcastChanges();
    }

    /** Server side of {@code StoreFromSlotPayload}: the cursor holds the belt, the clicked slot holds the item to store. */
    public static int handleFromSlot(ServerPlayer player, int containerId, int slotIndex, boolean takeWholeStack) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu.containerId != containerId || !menu.stillValid(player)) return 0;
        if (slotIndex < 0 || slotIndex >= menu.slots.size()) return 0;
        Slot slot = menu.slots.get(slotIndex);
        if (!slot.mayPickup(player)) return 0;

        // The belt must still be the authoritative cursor stack on the server.
        // Do not trust a client-only visual cursor or let this payload act on a
        // different item if the cursor changed before the packet arrived.
        ItemStack beltOnCursor = menu.getCarried();
        if (beltOnCursor.isEmpty() || !(beltOnCursor.getItem() instanceof UtilityBeltItem)
                || beltOnCursor.getCount() != 1) return 0;

        ItemStack source = slot.getItem();
        if (source.isEmpty()) return 0;

        int moved;
        if (takeWholeStack) {
            moved = deposit(beltOnCursor, () -> {}, source);
        } else {
            // Bundle-style right-click: offer exactly one item to the belt.
            ItemStack one = source.copy();
            one.setCount(1);
            moved = deposit(beltOnCursor, () -> {}, one);
            if (moved > 0) source.shrink(moved);
        }
        if (moved <= 0) return 0;

        // Explicitly re-assign the mutated cursor stack so the menu synchronizer
        // sends the updated belt component back to the client.
        menu.setCarried(beltOnCursor);
        if (source.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        menu.broadcastChanges();
        return moved;
    }
}
