package com.universalutilitybelt.client;

import com.universalutilitybelt.menu.NeoForgeBeltPouchMenuSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Presentation state for the expanded interactive equipped-belt pouch grid. */
public final class NeoForgeBeltTooltipState {
    private static boolean pinned;
    private static boolean modifierExpanded;
    private static boolean expanded;
    private static boolean controlWasDown;
    private static InventoryScreen screenSeen;

    private NeoForgeBeltTooltipState() {}

    /** Expanded by Alt+Shift but not pinned: look, do not touch. */
    public static boolean isDisplayOnly() { return expanded && !pinned; }

    public static boolean wasExpanded() { return expanded; }

    public static boolean isExpanded(InventoryScreen screen, Slot hovered) {
        if (screen != screenSeen) {
            screenSeen = screen;
            pinned = false;
            modifierExpanded = false;
        }
        Minecraft client = Minecraft.getInstance();
        ItemStack equipped = client.player == null ? ItemStack.EMPTY
                : com.universalutilitybelt.compat.AccessoryCompat.getEquippedBelt(client.player);
        if (equipped.isEmpty()) {
            pinned = false;
            modifierExpanded = false;
        }
        boolean overBelt = !equipped.isEmpty() && hovered != null && (hovered instanceof NeoForgeBeltPouchMenuSlot
                || ItemStack.isSameItemSameComponents(hovered.getItem(), equipped));
        if (!(client.hasAltDown() && client.hasShiftDown())) modifierExpanded = false;
        else if (overBelt) modifierExpanded = true;

        boolean control = client.hasControlDown();
        if (control && !controlWasDown && (pinned || modifierExpanded)) pinned = !pinned;
        controlWasDown = control;

        expanded = pinned || modifierExpanded;
        return expanded;
    }
}
