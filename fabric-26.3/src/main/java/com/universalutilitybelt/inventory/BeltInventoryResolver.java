package com.universalutilitybelt.inventory;

import com.universalutilitybelt.item.UtilityBeltItem;
import eu.pb4.trinkets.api.TrinketsApi;
import eu.pb4.trinkets.api.TrinketInventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Resolves the equipped belt live; InventoryMenu persists for the player's lifetime. */
public final class BeltInventoryResolver {
    private final Player owner;
    private int resolvedTick = Integer.MIN_VALUE;
    private ItemStack resolvedStack = ItemStack.EMPTY;
    private BeltInventory inventory;

    public BeltInventoryResolver(Player owner) { this.owner = owner; }

    public BeltInventory getInventory() {
        int tick = owner.tickCount;
        if (tick != resolvedTick) {
            ItemStack equipped = ItemStack.EMPTY;
            var attachment = TrinketsApi.getAttachment(owner);
            if (attachment != null) {
                TrinketInventory slot = attachment.getInventory("legs/belt");
                if (slot != null && slot.getContainerSize() > 0) equipped = slot.getItem(0);
            }
            if (equipped != resolvedStack) {
                resolvedStack = equipped;
                inventory = !equipped.isEmpty() && equipped.getItem() instanceof UtilityBeltItem
                        ? new BeltInventory(equipped) : null;
            }
            if (inventory != null) inventory.refreshFromOwner();
            resolvedTick = tick;
        }
        return inventory;
    }
}
