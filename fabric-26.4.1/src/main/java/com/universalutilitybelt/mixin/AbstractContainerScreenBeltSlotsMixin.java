package com.universalutilitybelt.mixin;

import com.universalutilitybelt.inventory.BeltPouchMenuSlot;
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
        if (!((Object) this instanceof InventoryScreen)) return;
        Slot slot = slotWidget == null ? null : slotWidget.slot();
        if (!(slot instanceof BeltPouchMenuSlot)) return;
        if (slot instanceof BeltPouchMenuSlot && com.universalutilitybelt.client.BeltTooltipState.isDisplayOnly()) {
            ci.cancel();
            return;
        }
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

        // The whole expanded panel counts as inside, including gaps and locked cells.
        if (com.universalutilitybelt.client.BeltTooltipState.wasExpanded()) {
            for (Slot pouch : player.containerMenu.slots) {
                if (!(pouch instanceof BeltPouchMenuSlot view) || view.universalutilitybelt$getBeltIndex() != 0 || !pouch.isActive()) continue;
                double panelX = screen.universalutilitybelt$leftPos() + pouch.x - 3;
                double panelY = screen.universalutilitybelt$topPos() + pouch.y - 4;
                if (mouseX >= panelX && mouseX < panelX + 56 && mouseY >= panelY && mouseY < panelY + 56) {
                    cir.setReturnValue(false);
                    return;
                }
            }
        }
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
