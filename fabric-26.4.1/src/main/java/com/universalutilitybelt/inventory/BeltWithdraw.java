package com.universalutilitybelt.inventory;

import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Server-authoritative withdrawal from a belt held on the cursor. */
public final class BeltWithdraw {
    private BeltWithdraw() {}

    /** Highest-numbered occupied slot, or -1 if the belt is empty. */
    public static int nextSlot(BeltInventory belt) {
        for (int i = belt.getContainerSize() - 1; i >= 0; i--) {
            if (!belt.getItem(i).isEmpty()) return i;
        }
        return -1;
    }

    /** True if the carried belt has a tool and the target slot is empty and accepts it. */
    public static boolean canWithdrawInto(ItemStack carriedBelt, Slot target) {
        if (carriedBelt.isEmpty() || !(carriedBelt.getItem() instanceof UtilityBeltItem)
                || carriedBelt.getCount() != 1) return false;
        if (!target.isActive() || target.hasItem()) return false;
        BeltInventory belt = new BeltInventory(carriedBelt);
        int index = nextSlot(belt);
        return index >= 0 && target.mayPlace(belt.getItem(index));
    }

    /**
     * Place the item first, verify the exact accepted stack, and only then
     * remove that amount from the belt. Returns the number actually moved.
     */
    public static int withdraw(ItemStack carriedBelt, Runnable changed, Slot target) {
        if (!canWithdrawInto(carriedBelt, target)) return 0;
        BeltInventory belt = new BeltInventory(carriedBelt, changed);
        int index = nextSlot(belt);
        if (index < 0) return 0;
        ItemStack stored = belt.getItem(index);
        int moved = Math.min(stored.getCount(),
                Math.min(target.getMaxStackSize(stored), stored.getMaxStackSize()));
        if (moved <= 0) return 0;

        ItemStack output = stored.copy();
        output.setCount(moved);
        target.setByPlayer(output);

        ItemStack accepted = target.getItem();
        if (accepted.isEmpty() || !ItemStack.isSameItemSameComponents(accepted, output)
                || accepted.getCount() != moved) {
            // A custom Slot may reject or partially accept setByPlayer(). Restore
            // its original (empty) state before leaving the belt untouched.
            target.set(ItemStack.EMPTY);
            target.setChanged();
            return 0;
        }

        ItemStack remainder = stored.copy();
        remainder.shrink(moved);
        belt.setItem(index, remainder.isEmpty() ? ItemStack.EMPTY : remainder);
        return moved;
    }

    /** Server side of WithdrawFromBeltPayload. */
    public static int handle(ServerPlayer player, int containerId, int slotIndex) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu.containerId != containerId || !menu.stillValid(player)) return 0;
        if (slotIndex < 0 || slotIndex >= menu.slots.size()) return 0;
        ItemStack beltOnCursor = menu.getCarried();
        // Do not move contents from the menu owner's belt back into one of its
        // own pouch slots through a detached carried-belt snapshot.
        if (menu instanceof BeltContainer beltMenu
                && beltOnCursor == beltMenu.getBeltInventory().getOwnerStack()
                && slotIndex < beltMenu.getBeltInventory().getContainerSize()) return 0;
        int moved = withdraw(beltOnCursor, () -> {}, menu.slots.get(slotIndex));
        if (moved <= 0) return 0;
        menu.setCarried(beltOnCursor);
        menu.broadcastChanges();
        return moved;
    }
}
