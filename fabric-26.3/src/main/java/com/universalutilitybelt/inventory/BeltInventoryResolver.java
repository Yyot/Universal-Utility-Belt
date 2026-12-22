package com.universalutilitybelt.inventory;

import eu.pb4.trinkets.api.TrinketsApi;
import eu.pb4.trinkets.api.TrinketInventory;
import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Resolves and refreshes the equipped belt at most once per player tick.
 * All nine InventoryMenu pouch slots share one resolver, avoiding repeated
 * Trinkets reflection and component copies for each slot read.
 */
public final class BeltInventoryResolver {
    private final Player owner;
    private int resolvedTick = Integer.MIN_VALUE;
    private ItemStack resolvedStack = ItemStack.EMPTY;
    private BeltInventory inventory;

    public BeltInventoryResolver(Player owner) {
        this.owner = owner;
    }

    public BeltInventory getInventory() {
        int tick = owner.tickCount;
        if (tick != resolvedTick) {
            ItemStack equipped = ItemStack.EMPTY;
            var attachment = TrinketsApi.getAttachment(owner);
            if (attachment != null) {
                TrinketInventory beltSlot = attachment.getInventory("legs/belt");
                if (beltSlot != null && beltSlot.getContainerSize() > 0) equipped = beltSlot.getItem(0);
            }
            if (equipped != resolvedStack) {
                resolvedStack = equipped;
                inventory = !equipped.isEmpty() && equipped.getItem() instanceof UtilityBeltItem
                        ? UtilityBeltItem.getInventory(equipped) : null;
            }
            if (inventory != null) inventory.refreshFromOwner();
            resolvedTick = tick;
        }
        return inventory;
    }
}
