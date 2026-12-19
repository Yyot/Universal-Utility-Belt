package com.universalutilitybelt.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Positions the live belt slots beside the vanilla inventory. The slots remain
 * ordinary InventoryMenu slots, preserving vanilla item rendering and click,
 * drag/drop, and shift-click behavior.
 */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenBeltSlotsMixin {
    @Unique private int universalutilitybelt$lastActiveSlotCount = -1;
    @Unique private int universalutilitybelt$lastCenteredLeftPos = Integer.MIN_VALUE;
    @Unique private int universalutilitybelt$appliedHorizontalOffset;

    @Inject(method = "containerTick", at = @At("TAIL"))
    private void universalutilitybelt$refreshSlotsWhenTierChanges(CallbackInfo ci) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !(player.containerMenu instanceof net.minecraft.world.inventory.InventoryMenu menu)) return;

        int firstBeltSlot = menu.slots.size() - 9;
        int activeSlots = 0;
        for (int i = firstBeltSlot; i < menu.slots.size(); i++) {
            if (menu.slots.get(i).isActive()) activeSlots++;
        }

        var screen = (AbstractContainerScreenAccessor) this;
        int currentLeftPos = screen.universalutilitybelt$leftPos();
        int desiredOffset = activeSlots > 0 ? 11 : 0;
        boolean screenRepositioned = currentLeftPos != this.universalutilitybelt$lastCenteredLeftPos;
        if (screenRepositioned || desiredOffset != this.universalutilitybelt$appliedHorizontalOffset) {
            int baseLeftPos = screenRepositioned
                    ? currentLeftPos
                    : currentLeftPos - this.universalutilitybelt$appliedHorizontalOffset;
            int newLeftPos = baseLeftPos + desiredOffset;
            screen.universalutilitybelt$setLeftPos(newLeftPos);
            screen.universalutilitybelt$refreshSlotWidgets();
            this.universalutilitybelt$lastCenteredLeftPos = newLeftPos;
            this.universalutilitybelt$appliedHorizontalOffset = desiredOffset;
        }

        // The vanilla recipe book opens to the left of the inventory. Mirror
        // the belt column to the right only while that panel is actually open.
        boolean recipeBookOpen = ((InventoryScreenAccessor) this)
                .universalutilitybelt$recipeBookComponent().isVisible();
        int desiredSlotX = recipeBookOpen ? 178 : -18;
        boolean slotLayoutChanged = false;
        for (int i = firstBeltSlot; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            int desiredSlotY = 18 + (i - firstBeltSlot) * 18 - 21;
            if (slot.x != desiredSlotX || slot.y != desiredSlotY) {
                slot.x = desiredSlotX;
                slot.y = desiredSlotY;
                slotLayoutChanged = true;
            }
        }
        if (slotLayoutChanged || activeSlots != this.universalutilitybelt$lastActiveSlotCount) {
            this.universalutilitybelt$lastActiveSlotCount = activeSlots;
            screen.universalutilitybelt$refreshSlotWidgets();
        }
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void universalutilitybelt$drawBeltPanelExtension(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !(player.containerMenu instanceof net.minecraft.world.inventory.InventoryMenu menu)) return;

        int firstBeltSlot = menu.slots.size() - 9;
        int activeSlots = 0;
        for (int i = firstBeltSlot; i < menu.slots.size(); i++) {
            if (menu.slots.get(i).isActive()) activeSlots++;
        }
        if (activeSlots == 0) return;

        var screen = (AbstractContainerScreenAccessor) this;
        int leftPos = screen.universalutilitybelt$leftPos();
        int topPos = screen.universalutilitybelt$topPos();
        boolean recipeBookOpen = ((InventoryScreenAccessor) this)
                .universalutilitybelt$recipeBookComponent().isVisible();

        // Mirror the leather frame with the slot column: left when the recipe
        // book is closed, right when it is open. The slot column is 22px wide.
        int left = recipeBookOpen ? leftPos + 175 : leftPos - 21;
        int right = left + 22;
        int top = topPos - 7;
        int bottom = topPos - 3 + (activeSlots - 1) * 18 + 20;

        graphics.fill(left, top, right, bottom, 0xFF21100B);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, 0xFF6B3B25);
        graphics.fill(left + 2, top + 2, right - 2, bottom - 2, 0xFF815034);
        graphics.fill(left + 2, top + 2, left + 3, bottom - 2, 0xFFB87943);
        graphics.fill(right - 3, top + 2, right - 2, bottom - 2, 0xFF4A281A);

        for (int y = top + 5; y < bottom - 4; y += 6) {
            graphics.fill(left + 4, y, left + 5, y + 2, 0xFFE0A45A);
            graphics.fill(right - 5, y, right - 4, y + 2, 0xFFE0A45A);
        }

        graphics.fill(left + 9, top + 3, left + 13, top + 7, 0xFF3B1E12);
        graphics.fill(left + 10, top + 4, left + 12, top + 6, 0xFFFFC45E);
        graphics.fill(left + 9, bottom - 7, left + 13, bottom - 3, 0xFF3B1E12);
        graphics.fill(left + 10, bottom - 6, left + 12, bottom - 4, 0xFFFFC45E);
    }
}
