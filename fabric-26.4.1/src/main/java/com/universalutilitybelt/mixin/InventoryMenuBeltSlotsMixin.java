package com.universalutilitybelt.mixin;

import com.universalutilitybelt.compat.AccessoryCompat;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds only the currently unlocked slots of the equipped belt to the vanilla
 * player inventory. These slots are appended after vanilla's fixed slot range,
 * so the indices used by the vanilla inventory and crafting menu stay intact.
 */
@Mixin(InventoryMenu.class)
public abstract class InventoryMenuBeltSlotsMixin {
    @Invoker("addSlot")
    protected abstract Slot universalutilitybelt$invokeAddSlot(Slot slot);
    @Inject(method = "<init>", at = @At("TAIL"))
    private void universalutilitybelt$addEquippedBeltSlots(
            Inventory playerInventory, boolean active, Player owner, CallbackInfo ci) {
        ItemStack equippedBelt = AccessoryCompat.getEquippedBelt(owner);
        if (equippedBelt.isEmpty() || !(equippedBelt.getItem() instanceof UtilityBeltItem)) return;

        BeltInventory beltInventory = UtilityBeltItem.getInventory(equippedBelt);
        for (int slotIndex = 0; slotIndex < beltInventory.getContainerSize(); slotIndex++) {
            final int beltSlot = slotIndex;
            this.universalutilitybelt$invokeAddSlot(new Slot(beltInventory, beltSlot,
                    -18, 18 + beltSlot * 18, Slot.Section.INVENTORY) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return beltInventory.canPlaceItem(beltSlot, stack);
                }
            });
        }
    }
}
