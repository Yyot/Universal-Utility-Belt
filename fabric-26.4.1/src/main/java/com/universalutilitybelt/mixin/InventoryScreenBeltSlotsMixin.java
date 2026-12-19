package com.universalutilitybelt.mixin;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives the live pouch column beside the vanilla inventory a narrow leather
 * frame that matches the belt menu. The actual slots remain vanilla slots:
 * item rendering, click handling, drag/drop and shift-click are not replaced.
 */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenBeltSlotsMixin {
    @Unique private int universalutilitybelt$lastActiveSlotCount = -1;
    @Unique private int universalutilitybelt$lastCenteredLeftPos = Integer.MIN_VALUE;

    @Inject(method = "containerTick", at = @At("TAIL"))
    private void universalutilitybelt$refreshSlotsWhenTierChanges(CallbackInfo ci) {
        // The added pouch column makes the combined inventory 22px wider than
        // vanilla. Shift the vanilla panel right by half that width so the full
        // composition (leather strap + inventory) is centered as one unit.
        var screen = (AbstractContainerScreenAccessor) this;
        int currentLeftPos = screen.universalutilitybelt$leftPos();
        // Re-apply after a window resize, which recalculates leftPos on the same screen instance.
        if (currentLeftPos != this.universalutilitybelt$lastCenteredLeftPos) {
            screen.universalutilitybelt$setLeftPos(currentLeftPos + 11);
            screen.universalutilitybelt$refreshSlotWidgets();
            this.universalutilitybelt$lastCenteredLeftPos = currentLeftPos + 11;
        }
        Player player = Minecraft.getInstance().player;
        if (player == null || !(player.containerMenu instanceof net.minecraft.world.inventory.InventoryMenu menu)) return;
        int firstBeltSlot = menu.slots.size() - 9;
        int activeSlots = 0;
        for (int i = firstBeltSlot; i < menu.slots.size(); i++) {
            if (menu.slots.get(i).isActive()) activeSlots++;
        }
        if (activeSlots != this.universalutilitybelt$lastActiveSlotCount) {
            this.universalutilitybelt$lastActiveSlotCount = activeSlots;
            ((AbstractContainerScreenAccessor) this).universalutilitybelt$refreshSlotWidgets();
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

        // Slot widgets occupy x=-18..-2. This 22px strap is centered on them,
        // with a 3px leather lip on either side and a 4px breathing margin.
        int left = leftPos - 21;
        int right = leftPos + 1;
        int top = topPos + 14;
        int bottom = topPos + 18 + (activeSlots - 1) * 18 + 20;

        // Dark edge, warm leather face, and inset edge highlights.
        graphics.fill(left, top, right, bottom, 0xFF21100B);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, 0xFF6B3B25);
        graphics.fill(left + 2, top + 2, right - 2, bottom - 2, 0xFF815034);
        graphics.fill(left + 2, top + 2, left + 3, bottom - 2, 0xFFB87943);
        graphics.fill(right - 3, top + 2, right - 2, bottom - 2, 0xFF4A281A);

        // Fine gold stitching follows the outside of the leather strap.
        for (int y = top + 5; y < bottom - 4; y += 6) {
            graphics.fill(left + 4, y, left + 5, y + 2, 0xFFE0A45A);
            graphics.fill(right - 5, y, right - 4, y + 2, 0xFFE0A45A);
        }

        // Small brass rivets at the top and bottom visually anchor the strap.
        graphics.fill(left + 9, top + 3, left + 13, top + 7, 0xFF3B1E12);
        graphics.fill(left + 10, top + 4, left + 12, top + 6, 0xFFFFC45E);
        graphics.fill(left + 9, bottom - 7, left + 13, bottom - 3, 0xFF3B1E12);
        graphics.fill(left + 10, bottom - 6, left + 12, bottom - 4, 0xFFFFC45E);
    }
}
