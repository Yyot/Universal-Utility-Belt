package com.universalutilitybelt.mixin;

import com.universalutilitybelt.inventory.BeltPouchMenuSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenBeltSlotsMixin {
    @Unique private int universalutilitybelt$lastActiveSlotCount = -1;
    @Unique private boolean universalutilitybelt$lastRecipeBookOpen;

    @Inject(method = "containerTick", at = @At("TAIL"), remap = false)
    private void universalutilitybelt$positionBeltSlots(CallbackInfo ci) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !(player.containerMenu instanceof InventoryMenu menu)) return;
        var screen = (AbstractContainerScreenAccessor) this;
        boolean recipeBookOpen = ((AbstractRecipeBookScreenAccessor) this)
                .universalutilitybelt$recipeBookComponent().isVisible();
        int active = 0;
        boolean changed = false;
        for (Slot slot : menu.slots) {
            if (!(slot instanceof BeltPouchMenuSlot pouch)) continue;
            if (slot.isActive()) active++;
            int desiredX = recipeBookOpen ? 180 : -20;
            int desiredY = 18 + pouch.universalutilitybelt$getBeltIndex() * 18 - 15;
            SlotPositionAccessor accessor = (SlotPositionAccessor) slot;
            if (slot.x != desiredX || slot.y != desiredY) {
                accessor.universalutilitybelt$setX(desiredX);
                accessor.universalutilitybelt$setY(desiredY);
                changed = true;
            }
        }
        if (changed || active != universalutilitybelt$lastActiveSlotCount
                || recipeBookOpen != universalutilitybelt$lastRecipeBookOpen) {
            universalutilitybelt$lastActiveSlotCount = active;
            universalutilitybelt$lastRecipeBookOpen = recipeBookOpen;
            screen.universalutilitybelt$refreshSlotWidgets();
        }
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), remap = false)
    private void universalutilitybelt$drawLeatherRail(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !(player.containerMenu instanceof InventoryMenu menu)) return;
        int active = 0;
        for (Slot slot : menu.slots) if (slot instanceof BeltPouchMenuSlot && slot.isActive()) active++;
        if (active == 0) return;
        var screen = (AbstractContainerScreenAccessor) this;
        boolean recipeBookOpen = ((AbstractRecipeBookScreenAccessor) this)
                .universalutilitybelt$recipeBookComponent().isVisible();
        int left = screen.universalutilitybelt$leftPos() + (recipeBookOpen ? 177 : -23);
        int top = screen.universalutilitybelt$topPos() - 1;
        int right = left + 22;
        int bottom = screen.universalutilitybelt$topPos() + 3 + (active - 1) * 18 + 20;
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

    @Unique private static void universalutilitybelt$drawStud(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x, y, x + 4, y + 4, 0xFF32190F);
        graphics.fill(x + 1, y + 1, x + 3, y + 3, 0xFFD99B45);
        graphics.fill(x + 1, y + 1, x + 2, y + 2, 0xFFFFD27A);
    }
}
