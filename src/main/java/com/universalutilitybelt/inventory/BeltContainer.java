package com.universalutilitybelt.inventory;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Server-side menu for the belt inventory.
 * Layout: 9 belt slots in a single row, then standard player inventory below.
 */
public class BeltContainer extends AbstractContainerMenu {

    private final BeltInventory beltInv;

    public BeltContainer(int syncId, Inventory playerInv) {
        this(syncId, playerInv, new BeltInventory());
    }

    public BeltContainer(int syncId, Inventory playerInv, BeltInventory beltInv) {
        super(UniversalUtilityBelt.BELT_MENU, syncId);
        this.beltInv = beltInv;

        // Belt slots: compact 3x3 panel on the left.
        for (int i = 0; i < 9; i++) {
            int col = i % 3;
            int row = i / 3;
            this.addSlot(new BeltSlot(beltInv, i, 16 + col * 18, 42 + row * 18));
        }

        // Player inventory on the right, with the vanilla 3x9 + hotbar layout.
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 182 + col * 18, 42 + row * 18, Slot.Section.INVENTORY));
            }
        }

        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 182 + col * 18, 100, Slot.Section.HOTBAR));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isAlive();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        beltInv.refreshFromOwner();
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            if (index < 9) {
                // From belt to player inventory
                if (!this.moveItemStackTo(stack, 9, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // From player inventory to belt
                if (!this.moveItemStackTo(stack, 0, 9, false)) {
                    return ItemStack.EMPTY;
                }
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }

    @Override
    public void removed(Player player) {
        // Every successful menu mutation is persisted immediately by
        // BeltInventory.setChanged(). Do not commit the view again here:
        // it may have been refreshed or superseded by another server action.
        super.removed(player);
    }

    public BeltInventory getBeltInventory() {
        return beltInv;
    }

    /** Slot that enforces belt filtering rules. */
    static class BeltSlot extends Slot {
        private final int beltIndex;

        public BeltSlot(BeltInventory inv, int index, int x, int y) {
            super(inv, index, x, y, Slot.Section.CONTAINER);
            this.beltIndex = index;
        }

        @Override
        public ItemStack getItem() {
            // Refresh when a belt slot is read. This catches external server
            // returns/deposits before any menu operation can act on stale data.
            ((BeltInventory) this.container).refreshFromOwner();
            return super.getItem();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return ((BeltInventory) this.container).canPlaceItem(this.beltIndex, stack);
        }
    }
}
