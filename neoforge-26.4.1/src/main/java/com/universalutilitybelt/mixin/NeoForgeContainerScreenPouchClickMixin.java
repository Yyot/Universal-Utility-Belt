package com.universalutilitybelt.mixin;

import com.universalutilitybelt.client.NeoForgeBeltScreenInputGuard;
import com.universalutilitybelt.menu.NeoForgeBeltPouchMenuSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class NeoForgeContainerScreenPouchClickMixin {
 @Inject(method="mouseClicked",at=@At("HEAD"),cancellable=true,remap=false)
 private void universalutilitybelt$togglePouchGridLock(net.minecraft.client.input.MouseButtonEvent event,boolean doubleClick,
         CallbackInfoReturnable<Boolean> cir){
  if(!((Object)this instanceof InventoryScreen)||event.button()!=0
          ||!com.universalutilitybelt.client.NeoForgeBeltTooltipState.isControlDown())return;
  Slot hovered=((NeoForgeContainerScreenAccess)this).universalutilitybelt$getHoveredSlot();
  if(hovered instanceof NeoForgeBeltPouchMenuSlot&&hovered.isActive()){
   com.universalutilitybelt.client.NeoForgeBeltTooltipState.togglePinned();cir.setReturnValue(true);
  }
 }
    @Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$depositCursorOntoBelt(
            SlotWidget slotWidget, int button, int slotAction, ContainerInput clickType, CallbackInfo ci) {
        if (button != 0 && button != 1) return;
        if ((Object) this instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen) return;
        var player = Minecraft.getInstance().player;
        if (player == null || player.containerMenu == null) return;
        Slot slot = slotWidget == null ? null : slotWidget.slot();
        if (slot == null || !(slot.getItem().getItem() instanceof com.universalutilitybelt.NeoForgeContent.NeoForgeUtilityBeltItem)) return;
        net.minecraft.world.item.ItemStack carried = player.containerMenu.getCarried();
        if (carried.isEmpty() || carried.getItem() instanceof com.universalutilitybelt.NeoForgeContent.NeoForgeUtilityBeltItem) return;
        int menuSlot = player.containerMenu.slots.indexOf(slot);
        if (menuSlot < 0) return;
        com.universalutilitybelt.client.NeoForgeClientNetwork.depositOntoBelt(player.containerMenu.containerId, menuSlot, button == 0);
        ci.cancel();
    }

    @Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$guardPouchClickAfterLayoutMove(
            SlotWidget slotWidget, int button, int slotAction, ContainerInput clickType, CallbackInfo ci) {
        if (!((Object) this instanceof InventoryScreen)) return;
        Slot slot = slotWidget == null ? null : slotWidget.slot();
        if (slot instanceof NeoForgeBeltPouchMenuSlot && NeoForgeBeltScreenInputGuard.consumeIfArmed()) {
            ci.cancel();
        }
    }

    @Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$insidePouchRail(
            double mouseX, double mouseY, CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof InventoryScreen)) return;
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        var screen = (NeoForgeContainerScreenAccess) this;
        int left = screen.universalutilitybelt$left();
        int top = screen.universalutilitybelt$top();
        for (Slot slot : player.containerMenu.slots) {
            if (slot instanceof NeoForgeBeltPouchMenuSlot && slot.isActive()) {
                int x = left + slot.x;
                int y = top + slot.y;
                if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
                    cir.setReturnValue(false);
                    return;
                }
            }
        }
    }
}
