package com.universalutilitybelt.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import com.universalutilitybelt.mixin.AbstractContainerScreenAccessor;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Extends the vanilla player-inventory panel just far enough to frame the
 * equipped belt's live pouch slots. The slot widgets themselves remain vanilla.
 */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenBeltSlotsMixin {
    @Unique private int universalutilitybelt$lastActiveSlotCount = -1;

    @Inject(method = "containerTick", at = @At("TAIL"))
    private void universalutilitybelt$refreshSlotsWhenTierChanges(CallbackInfo ci) {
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

        // The pouch slots are positioned at x=-18 and y=18,36,... relative
        // to the vanilla panel. Draw a narrow framed extension behind them.
        var screen = (AbstractContainerScreenAccessor) this;
        int left = screen.universalutilitybelt$leftPos() - 22;
        int right = screen.universalutilitybelt$leftPos();
        int top = screen.universalutilitybelt$topPos() + 13;
        int bottom = screen.universalutilitybelt$topPos() + 18 + (activeSlots - 1) * 18 + 19;

        graphics.fill(left, top, right, bottom, 0xFF373737);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, 0xFF8B8B8B);
        graphics.fill(left + 2, top + 2, right - 2, bottom - 2, 0xFF555555);
    }
}
