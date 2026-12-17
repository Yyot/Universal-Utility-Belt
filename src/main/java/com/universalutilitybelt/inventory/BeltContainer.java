package com.universalutilitybelt.inventory;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Server-side menu for the belt inventory.
 * Coordinates match the 176x132 artwork supplied in belt_screen.zip.
 */
public class BeltContainer extends AbstractContainerMenu {

    private final BeltInventory beltInv;

    private static final int[] SLOT_X = {8, 26, 44, 62, 80, 98, 116, 134, 152};
    private static final int[] INVENTORY_ROWS = {54, 72, 90};
    private static final int HOTBAR_Y = 108;
    private static final int BELT_Y = 16;

    public BeltContainer(int syncId, Inventory playerInv) {
        this(syncId, playerInv, new BeltInventory());
    }

    public BeltContainer(int syncId, Inventory playerInv, BeltInventory beltInv) {
        super(UniversalUtilityBelt.BELT_MENU, syncId);
        this.beltInv = beltInv;

        for (int i = 0; i < 9; i++) {
            this.addSlot(new BeltSlot(beltInv, i, SLOT_X[i], BELT_Y));
        }

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9,
                        SLOT_X[col], INVENTORY_ROWS[row], Slot.Section.INVENTORY));
            }
        }

        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, SLOT_X[col], HOTBAR_Y, Slot.Section.HOTBAR));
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
                if (!this.moveItemStackTo(stack, 9, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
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
        super.removed(player);
    }

    public BeltInventory getBeltInventory() {
        return beltInv;
    }

    static class BeltSlot extends Slot {
        private final int beltIndex;

        public BeltSlot(BeltInventory inv, int index, int x, int y) {
            super(inv, index, x, y, Slot.Section.CONTAINER);
            this.beltIndex = index;
        }

        @Override
        public ItemStack getItem() {
            ((BeltInventory) this.container).refreshFromOwner();
            return super.getItem();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return ((BeltInventory) this.container).canPlaceItem(this.beltIndex, stack);
        }
    }
}
