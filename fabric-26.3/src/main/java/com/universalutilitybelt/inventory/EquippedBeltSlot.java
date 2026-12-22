package com.universalutilitybelt.inventory;

import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A stable menu slot that resolves its backing belt on every operation. */
public final class EquippedBeltSlot extends Slot implements BeltPouchMenuSlot {
    private final BeltInventoryResolver resolver;
    private final int beltIndex;

    public EquippedBeltSlot(BeltInventoryResolver resolver, int beltIndex, int x, int y) {
        super(new SimpleContainer(UtilityBeltItem.SLOT_COUNT), beltIndex, x, y, Slot.Section.INVENTORY);
        this.resolver = resolver;
        this.beltIndex = beltIndex;
    }

    @Override public int universalutilitybelt$getBeltIndex() { return beltIndex; }
    private BeltInventory currentInventory() {
        BeltInventory current = resolver.getInventory();
        return current == null || beltIndex >= current.getContainerSize() ? null : current;
    }
    @Override public boolean isActive() { return currentInventory() != null; }
    @Override public ItemStack getItem() {
        BeltInventory current = currentInventory();
        return current == null ? ItemStack.EMPTY : current.getItem(beltIndex);
    }
    @Override public void set(ItemStack stack) {
        BeltInventory current = currentInventory();
        if (current != null) current.setItem(beltIndex, stack);
    }
    @Override public ItemStack remove(int amount) {
        BeltInventory current = currentInventory();
        return current == null || amount <= 0 ? ItemStack.EMPTY : current.removeItem(beltIndex, amount);
    }
    @Override public void setByPlayer(ItemStack stack) { set(stack); }
    @Override public boolean mayPlace(ItemStack stack) {
        BeltInventory current = currentInventory();
        return current != null && current.canPlaceItem(beltIndex, stack);
    }
    @Override public boolean mayPickup(Player player) {
        return currentInventory() != null && !getItem().isEmpty();
    }
    @Override public int getMaxStackSize() {
        BeltInventory current = currentInventory();
        return current == null ? 0 : current.getMaxStackSize();
    }
    @Override public int getMaxStackSize(ItemStack stack) {
        BeltInventory current = currentInventory();
        return current == null ? 0 : Math.min(current.getMaxStackSize(), stack.getMaxStackSize());
    }
    @Override public void setChanged() {
        BeltInventory current = currentInventory();
        if (current != null) current.setChanged();
    }
}
