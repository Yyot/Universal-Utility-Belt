package com.universalutilitybelt.inventory;

import com.universalutilitybelt.NeoForgeBeltInventory;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A true vanilla menu slot backed by the currently equipped belt pouch. */
public final class NeoForgeEquippedBeltSlot extends Slot implements NeoForgeBeltPouchMenuSlot {
    private final NeoForgeBeltInventoryResolver resolver;
    private final int beltIndex;

    public NeoForgeEquippedBeltSlot(NeoForgeBeltInventoryResolver resolver, int beltIndex, int x, int y) {
        super(new SimpleContainer(NeoForgeBeltInventory.SIZE), beltIndex, x, y, Slot.Section.INVENTORY);
        this.resolver = resolver;
        this.beltIndex = beltIndex;
    }

    @Override public int universalutilitybelt$getBeltIndex() { return beltIndex; }
    private NeoForgeBeltInventory currentInventory() {
        NeoForgeBeltInventory inventory = resolver.getInventory();
        return inventory == null || beltIndex >= inventory.getContainerSize() ? null : inventory;
    }
    @Override public boolean isActive() { return currentInventory() != null; }
    @Override public ItemStack getItem() {
        NeoForgeBeltInventory inventory = currentInventory();
        return inventory == null ? ItemStack.EMPTY : inventory.getItem(beltIndex);
    }
    @Override public void set(ItemStack stack) {
        NeoForgeBeltInventory inventory = currentInventory();
        if (inventory != null) inventory.setItem(beltIndex, stack);
    }
    @Override public ItemStack remove(int amount) {
        NeoForgeBeltInventory inventory = currentInventory();
        return inventory == null || amount <= 0 ? ItemStack.EMPTY : inventory.removeItem(beltIndex, amount);
    }
    @Override public void setByPlayer(ItemStack stack) { set(stack); }
    @Override public boolean mayPlace(ItemStack stack) {
        NeoForgeBeltInventory inventory = currentInventory();
        return inventory != null && inventory.canPlaceItem(beltIndex, stack);
    }
    @Override public boolean mayPickup(Player player) { return currentInventory() != null && !getItem().isEmpty(); }
    @Override public int getMaxStackSize() {
        NeoForgeBeltInventory inventory = currentInventory();
        return inventory == null ? 0 : inventory.getMaxStackSize();
    }
    @Override public int getMaxStackSize(ItemStack stack) {
        NeoForgeBeltInventory inventory = currentInventory();
        return inventory == null ? 0 : Math.min(inventory.getMaxStackSize(), stack.getMaxStackSize());
    }
    @Override public void setChanged() {
        NeoForgeBeltInventory inventory = currentInventory();
        if (inventory != null) inventory.setChanged();
    }
}
