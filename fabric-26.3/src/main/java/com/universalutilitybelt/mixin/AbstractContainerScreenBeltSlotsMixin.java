package com.universalutilitybelt.mixin;

import com.universalutilitybelt.inventory.BeltPouchMenuSlot;
import com.universalutilitybelt.client.BeltScreenInputGuard;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenBeltSlotsMixin {
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$togglePouchGridLock(net.minecraft.client.input.MouseButtonEvent event,
            boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof InventoryScreen) || event.button() != 0
                || !com.universalutilitybelt.client.BeltTooltipState.isControlDown()) return;
        Slot hovered = ((AbstractContainerScreenAccessor) this).universalutilitybelt$getHoveredSlot();
        if (hovered instanceof BeltPouchMenuSlot && hovered.isActive()) {
            com.universalutilitybelt.client.BeltTooltipState.togglePinned();
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$guardPouchClickAfterLayoutMove(
            Slot slot, int slotId, int buttonNum, ContainerInput clickType, CallbackInfo ci) {
        if (!((Object) this instanceof InventoryScreen) || !(slot instanceof BeltPouchMenuSlot)) return;
        if (BeltScreenInputGuard.consumeIfArmed()) ci.cancel();
    }

    @Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$includePouchRail(double mouseX, double mouseY,
            CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof InventoryScreen)) return;
        Player player = Minecraft.getInstance().player;
        if (player == null) return;
        var screen = (AbstractContainerScreenAccessor) this;
        int left = screen.universalutilitybelt$leftPos();
        int top = screen.universalutilitybelt$topPos();
        for (Slot slot : player.containerMenu.slots) {
            if (!(slot instanceof BeltPouchMenuSlot) || !slot.isActive()) continue;
            int x = left + slot.x, y = top + slot.y;
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
                cir.setReturnValue(false);
                return;
            }
        }
    }
}
