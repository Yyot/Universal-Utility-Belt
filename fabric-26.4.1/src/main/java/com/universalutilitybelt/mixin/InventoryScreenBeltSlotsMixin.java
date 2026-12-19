package com.universalutilitybelt.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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

    @Unique private int universalutilitybelt$lastActiveSlotCount = -1;
    @Unique private int universalutilitybelt$lastCenteredLeftPos = Integer.MIN_VALUE;
    @Unique private int universalutilitybelt$appliedHorizontalOffset;

    @Inject(method = "containerTick", at = @At("TAIL"), remap = false)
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
        boolean recipeBookOpen = ((AbstractRecipeBookScreenAccessor) (Object) this)
                .universalutilitybelt$recipeBookComponent().isVisible();
        // Center the combined inventory + belt rail in either layout. The
        // offset mirrors with the rail so opening the recipe book doesn't
        // leave the inventory shifted toward the wrong side.
        int desiredOffset = activeSlots > 0 ? (recipeBookOpen ? -11 : 11) : 0;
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

        // The vanilla recipe book opens to the left of the inventory. Keep the
        // leather rail on the free side, mirroring its slot column when open.
        int desiredSlotX = recipeBookOpen ? 178 : -18;
        boolean slotLayoutChanged = false;
        for (int i = firstBeltSlot; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            int desiredSlotY = 18 + (i - firstBeltSlot) * 18 - 16;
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
        boolean recipeBookOpen = ((AbstractRecipeBookScreenAccessor) (Object) this).universalutilitybelt$recipeBookComponent().isVisible();

        // A 22px leather rail frames standard 18px-spaced vanilla slots.
        int left = recipeBookOpen ? leftPos + 175 : leftPos - 21;
        int right = left + 22;
        int top = topPos - 2;
        int bottom = topPos + 2 + (activeSlots - 1) * 18 + 20;

        // Layered leather edge, warm center, and a subtle bevel to match the
        // vanilla inventory's dark recessed slot treatment.
        graphics.fill(left, top, right, bottom, 0xFF21100B);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, 0xFF56301F);
        graphics.fill(left + 2, top + 2, right - 2, bottom - 2, 0xFF805034);
        graphics.fill(left + 3, top + 3, left + 4, bottom - 3, 0xFFB87943);
        graphics.fill(right - 4, top + 3, right - 3, bottom - 3, 0xFF482719);

        // Fine saddle-stitch marks run down both sides of the leather.
        for (int y = top + 8; y < bottom - 7; y += 6) {
            graphics.fill(left + 5, y, left + 6, y + 2, 0xFFE0AD70);
            graphics.fill(right - 6, y, right - 5, y + 2, 0xFFE0AD70);
        }

        // Brass-colored rivets remain at both ends of the rail.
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
