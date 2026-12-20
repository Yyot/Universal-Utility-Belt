package com.universalutilitybelt.mixin;

import com.universalutilitybelt.inventory.BeltPouchMenuSlot;
import com.universalutilitybelt.item.UtilityBeltItem;
import com.universalutilitybelt.client.BeltScreenInputGuard;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Treats the equipped belt column as part of the player inventory's clickable
 * panel. Without this exception, AbstractContainerScreen classifies clicks in
 * the negative-x slots as outside clicks and drops the carried stack.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenBeltSlotsMixin {
    @Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$guardPouchClickAcrossRecipeBookTransition(
            SlotWidget slotWidget, int button, int slotAction, ContainerInput clickType, CallbackInfo ci) {
        Player player = Minecraft.getInstance().player;
        if (player != null && player.isCreative()) {
            boolean beltOnCursor = !player.containerMenu.getCarried().isEmpty()
                    && player.containerMenu.getCarried().getItem() instanceof UtilityBeltItem;
            Slot slot = slotWidget == null ? null : slotWidget.slot();
            boolean clickedBelt = slot != null && !slot.getItem().isEmpty()
                    && slot.getItem().getItem() instanceof UtilityBeltItem;
            if (beltOnCursor || clickedBelt) {
                // Stop the UI event before vanilla's creative inventory handler
                // can clone, move, replace, or otherwise mutate a belt stack.
                ci.cancel();
                return;
            }
        }
        if (!((Object) this instanceof InventoryScreen)) return;
        Slot slot = slotWidget == null ? null : slotWidget.slot();
        if (!(slot instanceof BeltPouchMenuSlot)) return;
        if (BeltScreenInputGuard.consumeIfArmed()) ci.cancel();
    }


    @Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$includeBeltSlotsInPanel(double mouseX, double mouseY,
            CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof InventoryScreen)) return;

        Player player = Minecraft.getInstance().player;
        if (player == null) return;

        var screen = (AbstractContainerScreenAccessor) this;
        int leftPos = screen.universalutilitybelt$leftPos();
        int topPos = screen.universalutilitybelt$topPos();
        var slots = player.containerMenu.slots;

        for (Slot slot : slots) {
            if (!(slot instanceof BeltPouchMenuSlot) || !slot.isActive()) continue;
            int left = leftPos + slot.x;
            int top = topPos + slot.y;
            if (mouseX >= left && mouseX < left + 16 && mouseY >= top && mouseY < top + 16) {
                cir.setReturnValue(false);
                return;
            }
        }
    }

}
