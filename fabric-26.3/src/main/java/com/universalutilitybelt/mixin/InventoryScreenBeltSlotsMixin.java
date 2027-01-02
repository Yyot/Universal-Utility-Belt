package com.universalutilitybelt.mixin;

import com.universalutilitybelt.inventory.BeltPouchMenuSlot;
import com.universalutilitybelt.client.BeltScreenInputGuard;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.Slot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the equipped-belt slots in a compact leather rail beside the vanilla
 * inventory. Slot coordinates are changed through a @Mutable accessor because
 * vanilla Slot coordinates are final; the normal menu slots still own all
 * inventory, rendering, and click behavior.
 */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenBeltSlotsMixin {

    @org.spongepowered.asm.mixin.Unique private int universalutilitybelt$lastActiveSlotCount = -1;
    @Unique private boolean universalutilitybelt$hasRecipeBookState;
    @Unique private boolean universalutilitybelt$lastRecipeBookOpen;

    @Inject(method = "containerTick", at = @At("TAIL"), remap = false)
    private void universalutilitybelt$refreshSlotsWhenTierChanges(CallbackInfo ci) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !(player.containerMenu instanceof net.minecraft.world.inventory.InventoryMenu menu)) return;

        int activeSlots = 0;
        for (Slot slot : menu.slots) {
            if (slot instanceof BeltPouchMenuSlot && slot.isActive()) activeSlots++;
        }

        var screen = (AbstractContainerScreenAccessor) this;
        boolean recipeBookOpen = ((AbstractRecipeBookScreenAccessor) (Object) this)
                .universalutilitybelt$recipeBookComponent().isVisible();

        // A mouse action can still be in flight as the recipe-book layout moves
        // the pouch column. Arm a short, one-shot guard for the next pouch click.
        if (this.universalutilitybelt$hasRecipeBookState
                && recipeBookOpen != this.universalutilitybelt$lastRecipeBookOpen) {
            BeltScreenInputGuard.armForLayoutTransition();
        }
        this.universalutilitybelt$hasRecipeBookState = true;
        this.universalutilitybelt$lastRecipeBookOpen = recipeBookOpen;

        // The vanilla recipe book opens to the left of the inventory. Keep the
        // leather rail on the free side, mirroring its slot column when open.
        boolean expanded = com.universalutilitybelt.client.BeltTooltipState.isExpanded(
                (InventoryScreen) (Object) this, universalutilitybelt$getHoveredSlot(screen));
        boolean slotLayoutChanged = false;
        for (Slot slot : menu.slots) {
            if (!(slot instanceof BeltPouchMenuSlot beltPouch)) continue;
            int index = beltPouch.universalutilitybelt$getBeltIndex();
            int desiredSlotX = expanded ? (recipeBookOpen ? 180 : -56) : (recipeBookOpen ? 180 : -20);
            int desiredSlotY = expanded ? 18 + (index / 3) * 18 : 18 + index * 18 - 15;
            if (expanded) desiredSlotX += (index % 3) * 18;
            SlotPositionAccessor position = (SlotPositionAccessor) (Object) slot;
            if (slot.x != desiredSlotX || slot.y != desiredSlotY) {
                position.universalutilitybelt$setX(desiredSlotX);
                position.universalutilitybelt$setY(desiredSlotY);
                slotLayoutChanged = true;
            }
        }
        if (slotLayoutChanged || activeSlots != this.universalutilitybelt$lastActiveSlotCount) {
            this.universalutilitybelt$lastActiveSlotCount = activeSlots;
            screen.universalutilitybelt$refreshSlotWidgets();
        }
    }


    @Inject(method = "extractRenderState", at = @At("HEAD"), remap = false)
    private void universalutilitybelt$drawBeltPanelExtension(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !(player.containerMenu instanceof InventoryMenu menu)) return;

        int activeSlots = 0;
        for (Slot slot : menu.slots) {
            if (slot instanceof BeltPouchMenuSlot && slot.isActive()) activeSlots++;
        }
        if (activeSlots == 0) return;

        var screen = (AbstractContainerScreenAccessor) this;
        int leftPos = screen.universalutilitybelt$leftPos();
        int topPos = screen.universalutilitybelt$topPos();
        boolean recipeBookOpen = ((AbstractRecipeBookScreenAccessor) (Object) this)
                .universalutilitybelt$recipeBookComponent().isVisible();

        boolean expanded = com.universalutilitybelt.client.BeltTooltipState.isExpanded(
                (InventoryScreen) (Object) this, screen.universalutilitybelt$getHoveredSlot());
        int left = leftPos + (expanded ? (recipeBookOpen ? 177 : -59) : (recipeBookOpen ? 177 : -23));
        int right = left + (expanded ? 56 : 22);
        int top = topPos + (expanded ? 14 : -1);
        int bottom = expanded ? top + 56 : topPos + 3 + (activeSlots - 1) * 18 + 20;

        graphics.fill(left, top, right, bottom, 0xFF21100B);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, 0xFF56301F);
        graphics.fill(left + 2, top + 2, right - 2, bottom - 2, 0xFF805034);
        graphics.fill(left + 3, top + 3, left + 4, bottom - 3, 0xFFB87943);
        graphics.fill(right - 4, top + 3, right - 3, bottom - 3, 0xFF482719);
        if (expanded) {
            universalutilitybelt$drawStud(graphics, left + 3, top + 3);
            universalutilitybelt$drawStud(graphics, right - 7, top + 3);
            universalutilitybelt$drawStud(graphics, left + 3, bottom - 7);
            universalutilitybelt$drawStud(graphics, right - 7, bottom - 7);
        } else {
            for (int y = top + 8; y < bottom - 7; y += 6) {
                graphics.fill(left + 5, y, left + 6, y + 2, 0xFFE0AD70);
                graphics.fill(right - 6, y, right - 5, y + 2, 0xFFE0AD70);
            }
            universalutilitybelt$drawStud(graphics, left + 9, top + 3);
            universalutilitybelt$drawStud(graphics, left + 9, bottom - 7);
        }
    }

    @Unique
    private static Slot universalutilitybelt$getHoveredSlot(AbstractContainerScreenAccessor screen) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.getWindow() == null) return null;
        double mouseX = client.mouseHandler.getScaledXPos(client.getWindow());
        double mouseY = client.mouseHandler.getScaledYPos(client.getWindow());
        int left = screen.universalutilitybelt$leftPos();
        int top = screen.universalutilitybelt$topPos();
        for (Slot slot : screen.universalutilitybelt$getMenu().slots) {
            if (slot.isActive() && mouseX >= left + slot.x && mouseX < left + slot.x + 16
                    && mouseY >= top + slot.y && mouseY < top + slot.y + 16) return slot;
        }
        return null;
    }

    @Unique
    private static void universalutilitybelt$drawStud(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x, y, x + 4, y + 4, 0xFF32190F);
        graphics.fill(x + 1, y + 1, x + 3, y + 3, 0xFFD99B45);
        graphics.fill(x + 1, y + 1, x + 2, y + 2, 0xFFFFD27A);
    }

}
