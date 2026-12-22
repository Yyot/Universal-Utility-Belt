package com.universalutilitybelt.mixin;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeContent;
import com.universalutilitybelt.compat.AccessoryCompat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Marker used to identify the appended live pouch slots. */
public interface NeoForgeBeltPouchMenuSlot {
    int universalutilitybelt$getBeltIndex();
}

/** Shared live resolver for the player's persistent InventoryMenu. */
final class NeoForgeBeltInventoryResolver {
    private final Player owner;
    private int resolvedTick = Integer.MIN_VALUE;
    private ItemStack resolvedStack = ItemStack.EMPTY;
    private NeoForgeBeltInventory inventory;
    NeoForgeBeltInventoryResolver(Player owner) { this.owner = owner; }
    NeoForgeBeltInventory getInventory() {
        int tick = owner.tickCount;
        if (tick != resolvedTick) {
            ItemStack equipped = AccessoryCompat.getEquippedBelt(owner);
            if (equipped != resolvedStack) {
                resolvedStack = equipped;
                inventory = !equipped.isEmpty()
                        && equipped.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem
                        ? new NeoForgeBeltInventory(equipped) : null;
            }
            if (inventory != null) inventory.refreshFromOwner();
            resolvedTick = tick;
        }
        return inventory;
    }
}
