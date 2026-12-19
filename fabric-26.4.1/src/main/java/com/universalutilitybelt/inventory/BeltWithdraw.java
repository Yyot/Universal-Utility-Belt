package com.universalutilitybelt.inventory;

import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Takes tools out of a belt that is on the cursor, for good (they are not borrowed), without opening the
 * belt screen. Each click moves one belt slot's contents into the clicked empty slot, working backwards:
 * the highest-numbered occupied belt slot first. The belt stores no deposit order, so "latest" means
 * highest slot number. The client uses {@link #canWithdrawInto} to decide whether to intercept the click;
 * the server repeats every check in {@link #handle}.
 */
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
        if (carriedBelt.isEmpty() || !(carriedBelt.getItem() instanceof UtilityBeltItem) || carriedBelt.getCount() != 1) return false;
        if (!target.isActive() || target.hasItem()) return false;
        BeltInventory belt = new BeltInventory(carriedBelt);
        int index = nextSlot(belt);
        return index >= 0 && target.mayPlace(belt.getItem(index));
    }

    /** Moves the belt's next tool into {@code target}. Returns true if something moved. */
    public static boolean withdraw(ItemStack carriedBelt, Runnable changed, Slot target) {
        if (!canWithdrawInto(carriedBelt, target)) return false;
        BeltInventory belt = new BeltInventory(carriedBelt, changed);
        int index = nextSlot(belt);
        ItemStack stack = belt.getItem(index);
        int moved = Math.min(stack.getCount(), Math.min(target.getMaxStackSize(stack), stack.getMaxStackSize()));
        if (moved <= 0) return false;

        ItemStack out = stack.copy();
        out.setCount(moved);
        ItemStack rest = stack.copy();
        rest.shrink(moved);

        target.setByPlayer(out);
        // Only remove it from the belt once the slot really holds it, so nothing can be lost.
        if (!target.hasItem()) return false;
        belt.setItem(index, rest.isEmpty() ? ItemStack.EMPTY : rest);
        return true;
    }

    /** Server side of {@code WithdrawFromBeltPayload}. */
    public static void handle(ServerPlayer player, int containerId, int slotIndex) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu.containerId != containerId || !menu.stillValid(player)) return;
        if (slotIndex < 0 || slotIndex >= menu.slots.size()) return;
        ItemStack beltOnCursor = menu.getCarried();
        if (!withdraw(beltOnCursor, () -> {}, menu.slots.get(slotIndex))) return;
        // Re-assign the cursor stack so the updated container component is synchronized,
        // while the belt itself remains held instead of being placed in the clicked slot.
        menu.setCarried(beltOnCursor);
        menu.broadcastChanges();
    }
}
