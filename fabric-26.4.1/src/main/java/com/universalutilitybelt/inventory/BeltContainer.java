package com.universalutilitybelt.inventory;

import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Server-side menu for the belt inventory.
 * Layout: 9 belt slots in a single row, then standard player inventory below.
 */
public class BeltContainer extends AbstractContainerMenu {

    private final BeltInventory beltInv;
    private final DataSlot unlockedBeltSlots = DataSlot.standalone();

    public BeltContainer(int syncId, Inventory playerInv) {
        this(syncId, playerInv, new BeltInventory());
    }

    public BeltContainer(int syncId, Inventory playerInv, BeltInventory beltInv) {
        super(UniversalUtilityBelt.BELT_MENU, syncId);
        this.beltInv = beltInv;
        this.unlockedBeltSlots.set(beltInv.getContainerSize());

        // Keep all nine menu slot indexes present on both client and server.
        // The unlocked capacity is synchronized separately so player inventory
        // slot indexes cannot shift between lower-tier and max-tier belts.
        for (int i = 0; i < UtilityBeltItem.SLOT_COUNT; i++) {
            this.addSlot(new BeltSlot(beltInv, i, 8 + i * 18, 18, unlockedBeltSlots));
        }
        this.addDataSlot(unlockedBeltSlots);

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

    public int getUnlockedBeltSlots() {
        return unlockedBeltSlots.get();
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
            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                    && slotId >= 0 && slotId < UtilityBeltItem.SLOT_COUNT) {
                ItemStack carried = player.containerMenu.getCarried();
                if (UniversalUtilityBelt.isBorrowedToolStack(carried)) {
                    if (!UniversalUtilityBelt.returnBorrowedCursor(serverPlayer, carried)) {
                        serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                                "This borrowed tool has no active return record."), true);
                    }
                    return;
                }
            }
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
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
            if (!player.level().isClientSide() && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                    && index >= UtilityBeltItem.SLOT_COUNT
                    && UniversalUtilityBelt.isBorrowedToolStack(stack)) {
                UniversalUtilityBelt.returnBorrowedCursor(serverPlayer, stack);
                return ItemStack.EMPTY;
            }
            result = stack.copy();
            if (index < UtilityBeltItem.SLOT_COUNT) {
                // From belt to player inventory
                if (!this.moveItemStackTo(stack, UtilityBeltItem.SLOT_COUNT, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // From player inventory to unlocked belt slots
                if (!this.moveItemStackTo(stack, 0, UtilityBeltItem.SLOT_COUNT, false)) {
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

    /** Slot that enforces belt filtering and tier capacity rules. */
    static class BeltSlot extends Slot {
        private final int beltIndex;
        private final DataSlot unlockedSlots;

        public BeltSlot(BeltInventory inv, int index, int x, int y, DataSlot unlockedSlots) {
            super(inv, index, x, y, Slot.Section.CONTAINER);
            this.beltIndex = index;
            this.unlockedSlots = unlockedSlots;
        }

        @Override
        public ItemStack getItem() {
            if (this.beltIndex >= this.unlockedSlots.get()) return ItemStack.EMPTY;
            // Slot reads stay side-effect free; authoritative refresh happens
            // before server clicks and shift-click transfers.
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
