package com.universalutilitybelt.client;

import com.universalutilitybelt.inventory.BeltPouchMenuSlot;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.Slot;

/** Presentation state for the expanded interactive equipped-belt pouch grid. */
public final class BeltTooltipState {
    private static boolean pinned;
    private static boolean modifierExpanded;
    private BeltTooltipState() {}
    public static boolean isPinned() { return pinned; }
    public static boolean isControlDown() {
        long window = Minecraft.getInstance().getWindow().getWindow();
        return InputConstants.isKeyDown(window, InputConstants.KEY_LCONTROL)
                || InputConstants.isKeyDown(window, InputConstants.KEY_RCONTROL);
    }
    private static boolean isAltShiftDown() {
        long window = Minecraft.getInstance().getWindow().getWindow();
        boolean alt = InputConstants.isKeyDown(window, InputConstants.KEY_LALT)
                || InputConstants.isKeyDown(window, InputConstants.KEY_RALT);
        boolean shift = InputConstants.isKeyDown(window, InputConstants.KEY_LSHIFT)
                || InputConstants.isKeyDown(window, InputConstants.KEY_RSHIFT);
        return alt && shift;
    }
    public static void togglePinned() { pinned = !pinned; }
    public static boolean isExpanded(InventoryScreen screen, Slot hovered) {
        boolean modifiersDown = isAltShiftDown();
        if (!modifiersDown) modifierExpanded = false;
        else if (hovered instanceof BeltPouchMenuSlot) modifierExpanded = true;
        return pinned || modifierExpanded;
    }
}
