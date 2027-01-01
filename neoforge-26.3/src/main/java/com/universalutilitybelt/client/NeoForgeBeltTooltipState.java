package com.universalutilitybelt.client;

import com.universalutilitybelt.menu.NeoForgeBeltPouchMenuSlot;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.Slot;

/** Presentation state for the expanded interactive equipped-belt pouch grid. */
public final class NeoForgeBeltTooltipState {
    private static boolean pinned;
    private static boolean modifierExpanded;
    private NeoForgeBeltTooltipState() {}
    public static boolean isPinned() { return pinned; }
    public static boolean isControlDown() {
        long window = Minecraft.getInstance().getWindow().getWindow();
        return InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_CONTROL)
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_CONTROL);
    }
    private static boolean isAltShiftDown() {
        long window = Minecraft.getInstance().getWindow().getWindow();
        boolean alt = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_ALT)
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_ALT);
        boolean shift = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
        return alt && shift;
    }
    public static void togglePinned() { pinned = !pinned; }
    public static boolean isExpanded(InventoryScreen screen, Slot hovered) {
        boolean modifiersDown = isAltShiftDown();
        if (!modifiersDown) modifierExpanded = false;
        else if (hovered instanceof NeoForgeBeltPouchMenuSlot) modifierExpanded = true;
        return pinned || modifierExpanded;
    }
}
