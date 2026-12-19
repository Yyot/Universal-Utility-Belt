package com.universalutilitybelt.inventory;

import com.universalutilitybelt.UniversalUtilityBelt;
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

    public BeltContainer(int syncId, Inventory playerInv) {
        this(syncId, playerInv, new BeltInventory());
    }

    public BeltContainer(int syncId, Inventory playerInv, BeltInventory beltInv) {
        super(UniversalUtilityBelt.BELT_MENU, syncId);
        this.beltInv = beltInv;

        // Only unlocked tier slots are exposed; keep the row centered.
        int beltSlotCount = beltInv.getContainerSize();
        int firstSlotX = 8 + (9 - beltSlotCount) * 9;
        for (int i = 0; i < beltSlotCount; i++) this.addSlot(new BeltSlot(beltInv, i, firstSlotX + i * 18, 18));

        // Player main inventory (3 rows of 9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 50 + row * 18, Slot.Section.INVENTORY));
            }
        }

        // Player hotbar
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, 108, Slot.Section.HOTBAR));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isAlive() && beltInv.isOwnerInInventory(player);
    }

    /**
     * Re-read the belt's authoritative component before vanilla processes any
     * menu click. Cursor deposits, radial swaps, and other server actions can
     * mutate the owning ItemStack while this menu's SimpleContainer is idle;
     * without this refresh, the next ordinary click would persist its stale
     * snapshot over those newer contents.
     */
    @Override
    public void clicked(int slotId, int button, ContainerInput clickType, Player player) {
        // The client menu is constructed without the owning belt stack, so its
        // owner-based stillValid check is expected to fail. Keep vanilla's local
        // click prediction enabled on the client; validate and refresh only on
        // the authoritative server before it applies the click.
        if (!player.level().isClientSide()) {
            if (!stillValid(player)) return;
            beltInv.refreshFromOwner();
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // The belt may have been moved out of player storage while this menu
        // was open. Refuse any further transfer rather than acting on a stale
        // snapshot or detached owner stack.
        // The client-side menu has no owner stack. Let it predict the transfer;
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
            if (index < beltInv.getContainerSize()) {
                // From belt to player inventory
                if (!this.moveItemStackTo(stack, beltInv.getContainerSize(), this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // From player inventory to belt
                if (!this.moveItemStackTo(stack, 0, beltInv.getContainerSize(), false)) {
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
            // Slot reads must be side-effect free. Refreshing the entire backing
            // inventory here can replace stacks while vanilla is processing a
            // click/transfer, leaving both the source and copied destination
            // stack present. BeltInventory persists mutations immediately;
            // quickMoveStack performs any required owner refresh before a
            // transfer begins.
            return super.getItem();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return ((BeltInventory) this.container).canPlaceItem(this.beltIndex, stack);
        }
    }
}
