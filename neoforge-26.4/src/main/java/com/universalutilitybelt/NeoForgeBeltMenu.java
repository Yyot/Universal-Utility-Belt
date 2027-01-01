package com.universalutilitybelt;

import com.universalutilitybelt.compat.AccessoryCompat;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class NeoForgeBeltMenu extends AbstractContainerMenu {
    private final NeoForgeBeltInventory belt;

    public NeoForgeBeltMenu(int id, Inventory inventory) {
        this(id, inventory, findBeltStack(inventory.player));
    }

    public NeoForgeBeltMenu(int id, Inventory inventory, ItemStack beltStack) {
        super(NeoForgeContent.BELT_MENU.get(), id);
        this.belt = new NeoForgeBeltInventory(beltStack, inventory.player);
        for (int i = 0; i < 9; i++) addSlot(new BeltSlot(belt, i, 8 + i * 18, 18));
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 50 + row * 18, Slot.Section.INVENTORY));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 108, Slot.Section.HOTBAR));
    }

    public static ItemStack findBeltStack(Player player) {
        ItemStack equipped = AccessoryCompat.getEquippedBelt(player);

        // Prefer a belt that actually contains tools. An empty belt earlier in
        // inventory order must not hide a stocked belt in a later slot.
        ItemStack firstEmptyBelt = ItemStack.EMPTY;
        if (equipped.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) {
            if (!new NeoForgeBeltInventory(equipped).isEmpty()) return equipped;
            firstEmptyBelt = equipped;
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!(stack.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)) continue;
            if (firstEmptyBelt.isEmpty()) firstEmptyBelt = stack;
            if (!new NeoForgeBeltInventory(stack).isEmpty()) return stack;
        }
        return firstEmptyBelt;
    }

    public static void open(ServerPlayer player) {
        ItemStack beltStack = findBeltStack(player);
        if (beltStack.isEmpty()) return;
        player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                (id, inventory, owner) -> new NeoForgeBeltMenu(id, inventory, beltStack),
                Component.translatable("container.universalutilitybelt.belt")));
    }

    public NeoForgeBeltInventory getBeltInventory() { return belt; }

    @Override public boolean stillValid(Player player) {
        return player.isAlive() && belt.isOwnerInInventory(player);
    }

    /**
     * Refresh the exact owner stack before vanilla processes any click so an
     * idle menu cannot overwrite newer belt contents from another view.
     */
    @Override public void clicked(int slotId, int button, ContainerInput input, Player player) {
        // Preserve vanilla client-side click prediction. The client menu can
        // temporarily lack the authoritative equipped-belt reference; validate
        // and refresh only on the server before applying the actual mutation.
        if (!player.level().isClientSide()) {
            if (!stillValid(player)) return;
            belt.refreshFromOwner();
            if (player instanceof ServerPlayer serverPlayer && slotId >= 0 && slotId < 9) {
                ItemStack carried = player.containerMenu.getCarried();
                if (NeoForgeBorrowedToolManager.isBorrowedToolStack(carried)) {
                    if (!NeoForgeBorrowedToolManager.returnBorrowedCursor(serverPlayer, carried)) {
                        serverPlayer.sendSystemMessage(Component.literal(
                                "This borrowed tool has no active return record."), true);
                    }
                    return;
                }
            }
        }
        super.clicked(slotId, button, input, player);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        // Let the client predict quick-move transfers; the server remains
        // authoritative and refreshes the owner-bound inventory before moving.
        if (!player.level().isClientSide()) {
            if (!stillValid(player)) return ItemStack.EMPTY;
            belt.refreshFromOwner();
        }
        ItemStack result = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            if (!player.level().isClientSide() && player instanceof ServerPlayer serverPlayer && index >= 9
                    && NeoForgeBorrowedToolManager.isBorrowedToolStack(stack)) {
                NeoForgeBorrowedToolManager.returnBorrowedCursor(serverPlayer, stack);
                return ItemStack.EMPTY;
            }
            result = stack.copy();
            if (index < 9) {
                if (!moveItemStackTo(stack, 9, slots.size(), true)) return ItemStack.EMPTY;
            } else if (!moveItemStackTo(stack, 0, 9, false)) return ItemStack.EMPTY;
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        }
        return result;
    }

    private static final class BeltSlot extends Slot {
        private final int index;
        BeltSlot(NeoForgeBeltInventory inventory, int index, int x, int y) {
            super(inventory, index, x, y, Slot.Section.CONTAINER);
            this.index = index;
        }
        @Override public ItemStack getItem() {
            // Reads stay side-effect free; the menu refreshes its authoritative inventory before clicks.
            if (index >= ((NeoForgeBeltInventory) container).getContainerSize()) return ItemStack.EMPTY;
            return super.getItem();
        }
        @Override public boolean mayPickup(Player player) {
            return index < ((NeoForgeBeltInventory) container).getContainerSize() && super.mayPickup(player);
        }
        @Override public boolean mayPlace(ItemStack stack) {
            return ((NeoForgeBeltInventory) container).canPlaceItem(index, stack);
        }
    }
}
