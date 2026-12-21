package com.universalutilitybelt.inventory;

import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Server-side menu for the belt inventory.
 * Layout: 9 belt slots in a single row, then standard player inventory below.
 */
public class BeltContainer extends AbstractContainerMenu {

    private final BeltInventory beltInv;
    private final net.minecraft.world.inventory.DataSlot unlockedBeltSlots = net.minecraft.world.inventory.DataSlot.standalone();

    public BeltContainer(int syncId, Inventory playerInv) {
        this(syncId, playerInv, new BeltInventory());
    }

    public BeltContainer(int syncId, Inventory playerInv, BeltInventory beltInv) {
        super(UniversalUtilityBelt.BELT_MENU, syncId);
        this.beltInv = beltInv;
        this.unlockedBeltSlots.set(beltInv.getContainerSize());

        // Keep all nine menu indexes stable across belt tiers.
        for (int i = 0; i < UtilityBeltItem.SLOT_COUNT; i++) {
            this.addSlot(new BeltSlot(beltInv, i, 8 + i * 18, 18, unlockedBeltSlots));
        }
        this.addDataSlot(unlockedBeltSlots);

        // Player main inventory (3 rows of 9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 50 + row * 18));
            }
        }

        // Player hotbar
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, 108));
        }
    }

    public int getUnlockedBeltSlots() { return unlockedBeltSlots.get(); }

    @Override
    public boolean stillValid(Player player) {
        return player.isAlive() && beltInv.isOwnerInInventory(player);
    }

    /**
     * Refresh the authoritative owner before vanilla applies a click. Client
     * prediction remains enabled because its menu has no owner-stack reference.
     */
    @Override
    public void clicked(int slotId, int button, ContainerInput clickType, Player player) {
        if (!player.level().isClientSide()) {
            if (!stillValid(player)) return;
            beltInv.refreshFromOwner();
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // The client menu has no owner stack. Let it predict the transfer;
        // the server validates the owner and refreshes its authoritative view.
        if (!player.level().isClientSide()) {
            if (!stillValid(player)) return ItemStack.EMPTY;
            beltInv.refreshFromOwner();
        }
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
        private final net.minecraft.world.inventory.DataSlot unlockedSlots;

        public BeltSlot(BeltInventory inv, int index, int x, int y, net.minecraft.world.inventory.DataSlot unlockedSlots) {
            super(inv, index, x, y);
            this.beltIndex = index;
            this.unlockedSlots = unlockedSlots;
        }

        @Override
        public ItemStack getItem() {
            // Refresh when a belt slot is read. This catches external server
            // returns/deposits before any menu operation can act on stale data.
            if (this.beltIndex >= this.unlockedSlots.get()) return ItemStack.EMPTY;
            ((BeltInventory) this.container).refreshFromOwner();
            return super.getItem();
        }

        @Override
        public boolean mayPickup(Player player) {
            return this.beltIndex < this.unlockedSlots.get() && super.mayPickup(player);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return this.beltIndex < this.unlockedSlots.get()
                    && ((BeltInventory) this.container).canPlaceItem(this.beltIndex, stack);
        }
    }
}
