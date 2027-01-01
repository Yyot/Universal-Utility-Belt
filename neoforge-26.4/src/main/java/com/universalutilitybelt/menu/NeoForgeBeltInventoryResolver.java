package com.universalutilitybelt.menu;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeContent;
import com.universalutilitybelt.compat.AccessoryCompat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Resolves the equipped belt without exposing mixin implementation classes. */
public final class NeoForgeBeltInventoryResolver {
    private final Player owner;
    private int resolvedTick = Integer.MIN_VALUE;
    private ItemStack resolvedStack = ItemStack.EMPTY;
    private NeoForgeBeltInventory inventory;

    public NeoForgeBeltInventoryResolver(Player owner) { this.owner = owner; }

    public NeoForgeBeltInventory getInventory() {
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