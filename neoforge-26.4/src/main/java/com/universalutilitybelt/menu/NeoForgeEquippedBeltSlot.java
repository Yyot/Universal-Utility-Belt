package com.universalutilitybelt.menu;

import com.universalutilitybelt.NeoForgeBeltInventory;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Live slot adapter for an equipped belt pouch. Kept outside the Mixin package. */
public final class NeoForgeEquippedBeltSlot extends Slot implements NeoForgeBeltPouchMenuSlot {
    private final NeoForgeBeltInventoryResolver resolver;
    private final int beltIndex;

    public NeoForgeEquippedBeltSlot(NeoForgeBeltInventoryResolver resolver, int beltIndex, int x, int y) {
        super(new SimpleContainer(9), beltIndex, x, y, Slot.Section.INVENTORY);
        this.resolver = resolver;
        this.beltIndex = beltIndex;
    }

    @Override public int universalutilitybelt$getBeltIndex() { return beltIndex; }
    private NeoForgeBeltInventory current() {
        NeoForgeBeltInventory inv = resolver.getInventory();
        return inv == null || beltIndex >= inv.getContainerSize() ? null : inv;
    }
    @Override public boolean isActive() { return current() != null; }
    @Override public ItemStack getItem() { NeoForgeBeltInventory inv = current(); return inv == null ? ItemStack.EMPTY : inv.getItem(beltIndex); }
    @Override public void set(ItemStack stack) { NeoForgeBeltInventory inv = current(); if (inv != null) inv.setItem(beltIndex, stack); }
    @Override public ItemStack remove(int amount) { NeoForgeBeltInventory inv = current(); return inv == null || amount <= 0 ? ItemStack.EMPTY : inv.removeItem(beltIndex, amount); }
    @Override public void setByPlayer(ItemStack stack) { set(stack); }
    @Override public boolean mayPlace(ItemStack stack) { NeoForgeBeltInventory inv = current(); return inv != null && inv.canPlaceItem(beltIndex, stack); }
    @Override public boolean mayPickup(Player player) { return current() != null && !getItem().isEmpty(); }
    @Override public int getMaxStackSize() { NeoForgeBeltInventory inv = current(); return inv == null ? 0 : inv.getMaxStackSize(); }
    @Override public int getMaxStackSize(ItemStack stack) { NeoForgeBeltInventory inv = current(); return inv == null ? 0 : Math.min(inv.getMaxStackSize(), stack.getMaxStackSize()); }
    @Override public void setChanged() { NeoForgeBeltInventory inv = current(); if (inv != null) inv.setChanged(); }
}