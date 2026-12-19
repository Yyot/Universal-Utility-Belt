package com.universalutilitybelt.mixin;

import com.universalutilitybelt.inventory.BeltPouchMenuSlot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Treats the equipped belt column as part of the player inventory's clickable
 * panel. Without this exception, AbstractContainerScreen classifies clicks in
 * the negative-x slots as outside clicks and drops the carried stack.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenBeltSlotsMixin {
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
    @Inject(method = "extractRenderState", at = @At("HEAD"), remap = false)
    private void universalutilitybelt$drawBeltPanelExtension(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (!((Object) this instanceof InventoryScreen)) return;
        Player player = Minecraft.getInstance().player;
        if (player == null || !(player.containerMenu instanceof net.minecraft.world.inventory.InventoryMenu menu)) return;

        int activeSlots = 0;
        for (Slot slot : menu.slots) {
            if (slot instanceof BeltPouchMenuSlot && slot.isActive()) activeSlots++;
        }
        if (activeSlots == 0) return;

        var screen = (AbstractContainerScreenAccessor) this;
        int leftPos = screen.universalutilitybelt$leftPos();
        int topPos = screen.universalutilitybelt$topPos();
        boolean recipeBookOpen = ((AbstractRecipeBookScreenAccessor) this)
                .universalutilitybelt$recipeBookComponent().isVisible();

        int left = recipeBookOpen ? leftPos + 173 : leftPos - 23;
        int right = left + 22;
        int top = topPos - 1;
        int bottom = topPos + 3 + (activeSlots - 1) * 18 + 20;

        graphics.fill(left, top, right, bottom, 0xFF21100B);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, 0xFF56301F);
        graphics.fill(left + 2, top + 2, right - 2, bottom - 2, 0xFF805034);
        graphics.fill(left + 3, top + 3, left + 4, bottom - 3, 0xFFB87943);
        graphics.fill(right - 4, top + 3, right - 3, bottom - 3, 0xFF482719);
        for (int y = top + 8; y < bottom - 7; y += 6) {
            graphics.fill(left + 5, y, left + 6, y + 2, 0xFFE0AD70);
            graphics.fill(right - 6, y, right - 5, y + 2, 0xFFE0AD70);
        }
        universalutilitybelt$drawStud(graphics, left + 9, top + 3);
        universalutilitybelt$drawStud(graphics, left + 9, bottom - 7);
    }

    @Unique
    private static void universalutilitybelt$drawStud(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x, y, x + 4, y + 4, 0xFF32190F);
        graphics.fill(x + 1, y + 1, x + 3, y + 3, 0xFFD99B45);
        graphics.fill(x + 1, y + 1, x + 2, y + 2, 0xFFFFD27A);
    }

}
