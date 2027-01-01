package com.universalutilitybelt.client;

import com.universalutilitybelt.menu.NeoForgeBeltPouchMenuSlot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.Slot;

/** Presentation state for the expanded interactive equipped-belt pouch grid. */
public final class NeoForgeBeltTooltipState {
    private static boolean pinned;
    private static boolean modifierExpanded;
    private NeoForgeBeltTooltipState() {}
    public static boolean isPinned() { return pinned; }
    public static void togglePinned() { pinned = !pinned; }
    public static boolean isExpanded(InventoryScreen screen, Slot hovered) {
        boolean modifiersDown = Screen.hasAltDown() && Screen.hasShiftDown();
        if (!modifiersDown) modifierExpanded = false;
        else if (hovered instanceof NeoForgeBeltPouchMenuSlot) modifierExpanded = true;
        return pinned || modifierExpanded;
    }
}
