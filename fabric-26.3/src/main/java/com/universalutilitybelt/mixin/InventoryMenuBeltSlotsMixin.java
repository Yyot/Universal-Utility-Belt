package com.universalutilitybelt.mixin;

import com.universalutilitybelt.inventory.BeltPouchMenuSlot;
import com.universalutilitybelt.inventory.BeltInventoryResolver;
import com.universalutilitybelt.inventory.EquippedBeltSlot;
import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InventoryMenu.class)
public abstract class InventoryMenuBeltSlotsMixin {
    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$quickMoveFromBelt(Player player, int slotIndex,
            CallbackInfoReturnable<ItemStack> cir) {
        var slots = ((AbstractContainerMenuAddSlotInvoker) this).universalutilitybelt$getSlots();
        if (slotIndex < 0 || slotIndex >= slots.size()
                || !(slots.get(slotIndex) instanceof BeltPouchMenuSlot)) return;
        Slot sourceSlot = slots.get(slotIndex);
        if (!sourceSlot.isActive() || !sourceSlot.hasItem() || !sourceSlot.mayPickup(player)) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }
        ItemStack source = sourceSlot.getItem();
        ItemStack original = source.copy();
        int originalCount = source.getCount();
        boolean moved = ((AbstractContainerMenuAddSlotInvoker) this)
                .universalutilitybelt$invokeMoveItemStackTo(source, 9, 46, false);
        if (!moved || source.getCount() == originalCount) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }
        if (source.isEmpty()) sourceSlot.setByPlayer(ItemStack.EMPTY);
        else sourceSlot.setChanged();
        sourceSlot.onTake(player, source);
        cir.setReturnValue(original);
    }

    @Inject(method = "canTakeItemForPickAll", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$excludePouchesFromDoubleClick(
            ItemStack carried, Slot target, CallbackInfoReturnable<Boolean> cir) {
        if (target instanceof BeltPouchMenuSlot) cir.setReturnValue(false);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void universalutilitybelt$addEquippedBeltSlots(
            Inventory playerInventory, boolean active, Player owner, CallbackInfo ci) {
        BeltInventoryResolver resolver = new BeltInventoryResolver(owner);
        for (int i = 0; i < UtilityBeltItem.SLOT_COUNT; i++) {
            ((AbstractContainerMenuAddSlotInvoker) this).universalutilitybelt$invokeAddSlot(
                    new EquippedBeltSlot(resolver, i, -18, 18 + i * 18));
        }
    }
}
