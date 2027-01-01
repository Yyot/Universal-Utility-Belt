package com.universalutilitybelt.menu;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeContent;
import com.universalutilitybelt.compat.AccessoryCompat;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Live view of the equipped belt, shared by the pouch slots. Checked on every access so a
 * radial or packet change in the same tick can never be overwritten by an older copy.
 */
public final class NeoForgeBeltInventoryResolver {
    private final Player owner;
    private ItemStack resolvedStack = ItemStack.EMPTY;
    private Object seenContents;
    private NeoForgeBeltInventory inventory;

    public NeoForgeBeltInventoryResolver(Player owner) {
        this.owner = owner;
    }

    public NeoForgeBeltInventory getInventory() {
        ItemStack equipped = AccessoryCompat.getEquippedBelt(owner);
        if (equipped != resolvedStack) {
            resolvedStack = equipped;
            seenContents = null;
            inventory = !equipped.isEmpty() && equipped.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem
                    ? new NeoForgeBeltInventory(equipped) : null;
        }
        if (inventory != null) {
            Object contents = equipped.get(DataComponents.CONTAINER);
            if (contents != seenContents) {
                inventory.refreshFromOwner();
                seenContents = contents;
            }
        }
        return inventory;
    }
}
