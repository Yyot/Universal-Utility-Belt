package com.universalutilitybelt.inventory;

import com.universalutilitybelt.compat.AccessoryCompat;
import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A menu slot whose backing belt is looked up live on both logical sides.
 *
 * Kept outside the mixin package because this is a normal runtime class used
 * by menu and screen code, not a mixin class.
 */
public final class EquippedBeltSlot extends Slot implements BeltPouchMenuSlot {
    private final Player owner;
    private final int beltIndex;
    private ItemStack cachedOwner = ItemStack.EMPTY;
    private BeltInventory cachedInventory;

    public EquippedBeltSlot(Player owner, int beltIndex, int x, int y) {
        super(new SimpleContainer(UtilityBeltItem.SLOT_COUNT), beltIndex, x, y, Slot.Section.INVENTORY);
        this.owner = owner;
        this.beltIndex = beltIndex;
    }

    @Override
    public int universalutilitybelt$getBeltIndex() {
        return beltIndex;
    }

    private BeltInventory currentInventory() {
        ItemStack equipped = AccessoryCompat.getEquippedBelt(owner);
        if (equipped != cachedOwner) {
            cachedOwner = equipped;
            cachedInventory = !equipped.isEmpty() && equipped.getItem() instanceof UtilityBeltItem
                    ? UtilityBeltItem.getInventory(equipped) : null;
        }
        if (cachedInventory != null) cachedInventory.refreshFromOwner();
        if (cachedInventory == null || beltIndex >= cachedInventory.getContainerSize()) return null;
        return cachedInventory;
    }

    @Override
    public boolean isActive() {
        return currentInventory() != null;
    }

    @Override
    public ItemStack getItem() {
        BeltInventory inventory = currentInventory();
        return inventory == null ? ItemStack.EMPTY : inventory.getItem(beltIndex);
    }

    @Override
    public void set(ItemStack stack) {
        BeltInventory inventory = currentInventory();
        if (inventory != null) inventory.setItem(beltIndex, stack);
    }

    @Override
    public ItemStack remove(int amount) {
        BeltInventory inventory = currentInventory();
        return inventory == null || amount <= 0 ? ItemStack.EMPTY : inventory.removeItem(beltIndex, amount);
    }

    @Override
    public void setByPlayer(ItemStack stack) {
        set(stack);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        BeltInventory inventory = currentInventory();
        return inventory != null && inventory.canPlaceItem(beltIndex, stack);
    }

    @Override
    public boolean mayPickup(Player player) {
        return currentInventory() != null && !getItem().isEmpty();
    }

    @Override
    public int getMaxStackSize() {
        BeltInventory inventory = currentInventory();
        return inventory == null ? 0 : inventory.getMaxStackSize();
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        BeltInventory inventory = currentInventory();
        return inventory == null ? 0 : Math.min(inventory.getMaxStackSize(), stack.getMaxStackSize());
    }

    @Override
    public void setChanged() {
        BeltInventory inventory = currentInventory();
        if (inventory != null) inventory.setChanged();
    }
}
