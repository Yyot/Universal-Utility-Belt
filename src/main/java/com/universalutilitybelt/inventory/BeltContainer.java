package com.universalutilitybelt.inventory;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Server-side menu for the belt inventory.
 * The custom leather UI uses a wide 9-slot row above the player inventory.
 */
public class BeltContainer extends AbstractContainerMenu {

    private final BeltInventory beltInv;

    // Coordinates are aligned to the nine pouch centers in belt_inventory.png.
    private static final int[] SLOT_X = {15, 41, 67, 93, 120, 147, 173, 200, 226};

    public BeltContainer(int syncId, Inventory playerInv) {
        this(syncId, playerInv, new BeltInventory());
    }

    public BeltContainer(int syncId, Inventory playerInv, BeltInventory beltInv) {
        super(UniversalUtilityBelt.BELT_MENU, syncId);
        this.beltInv = beltInv;

        // Nine belt pouches across the top.
        for (int i = 0; i < 9; i++) {
            this.addSlot(new BeltSlot(beltInv, i, SLOT_X[i], 24));
        }

        // Player main inventory: three rows of nine.
        int[] inventoryRows = {63, 85, 107};
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9,
                        SLOT_X[col], inventoryRows[row], Slot.Section.INVENTORY));
            }
        }

        // Player hotbar.
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, SLOT_X[col], 135, Slot.Section.HOTBAR));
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
        // Every successful menu mutation is persisted immediately by BeltInventory.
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
            ((BeltInventory) this.container).refreshFromOwner();
            return super.getItem();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return ((BeltInventory) this.container).canPlaceItem(this.beltIndex, stack);
        }
    }
}
