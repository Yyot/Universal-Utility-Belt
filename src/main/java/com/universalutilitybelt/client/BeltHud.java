package com.universalutilitybelt.client;

import com.universalutilitybelt.inventory.BeltInventory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.lwjgl.glfw.GLFW;

/** Minimal draggable 3x3 belt HUD: only the numbered slot boxes are rendered. */
public final class BeltHud {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("universalutilitybelt", "belt_inventory_hud");
    private static final int SIZE = 54;
    private static boolean dragging;
    private static boolean wasLeftDown;
    private static double lastMouseX;
    private static double lastMouseY;
    private static int dragX;
    private static int dragY;

    private BeltHud() {}

    public static void register() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, ID, BeltHud::render);
        ClientTickEvents.END_CLIENT_TICK.register(BeltHud::tickDrag);
    }

    private static int defaultX() { return 8; }
    private static int defaultY(Minecraft client) { return Math.max(8, client.getWindow().getGuiScaledHeight() / 2 - SIZE / 2); }
    private static int hudX() { return BeltClientConfig.beltHudX() < 0 ? defaultX() : BeltClientConfig.beltHudX(); }
    private static int hudY(Minecraft client) { return BeltClientConfig.beltHudY() < 0 ? defaultY(client) : BeltClientConfig.beltHudY(); }

    private static void tickDrag(Minecraft client) {
        if (!BeltClientConfig.beltHudEnabled() || client.player == null || client.level == null
                || client.screen != null || client.getWindow().getWidth() <= 0 || client.getWindow().getHeight() <= 0) {
            dragging = false;
            wasLeftDown = false;
            return;
        }

        long handle = client.getWindow().getWindow();
        double[] cursorX = new double[1];
        double[] cursorY = new double[1];
        GLFW.glfwGetCursorPos(handle, cursorX, cursorY);
        double mouseX = cursorX[0] * client.getWindow().getGuiScaledWidth() / client.getWindow().getWidth();
        double mouseY = cursorY[0] * client.getWindow().getGuiScaledHeight() / client.getWindow().getHeight();
        boolean leftDown = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

        if (leftDown && !wasLeftDown) {
            int x = hudX();
            int y = hudY(client);
            if (mouseX >= x && mouseX < x + SIZE && mouseY >= y && mouseY < y + SIZE) {
                dragging = true;
                dragX = (int) mouseX - x;
                dragY = (int) mouseY - y;
            }
        } else if (leftDown && dragging) {
            int maxX = Math.max(0, client.getWindow().getGuiScaledWidth() - SIZE);
            int maxY = Math.max(0, client.getWindow().getGuiScaledHeight() - SIZE);
            int x = Math.max(0, Math.min(maxX, (int) mouseX - dragX));
            int y = Math.max(0, Math.min(maxY, (int) mouseY - dragY));
            BeltClientConfig.setBeltHudPositionDuringDrag(x, y);
        } else if (!leftDown && wasLeftDown && dragging) {
            dragging = false;
            BeltClientConfig.save();
        }

        wasLeftDown = leftDown;
        lastMouseX = mouseX;
        lastMouseY = mouseY;
    }

    private static void render(GuiGraphicsExtractor graphics) {
        if (!BeltClientConfig.beltHudEnabled()) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;

        BeltInventory belt = UniversalUtilityBeltClient.findBelt(client);
        if (belt == null) return;

        int left = hudX();
        int top = hudY(client);
        for (int slot = 0; slot < 9; slot++) {
            int col = slot % 3;
            int row = slot / 3;
            int x = left + col * 18;
            int y = top + row * 18;
            graphics.fill(x, y, x + 18, y + 18, 0xB51B120D);
            graphics.outline(x, y, 18, 18, 0xFF9B7046);

            ItemStack stack = belt.getItem(slot);
            if (!stack.isEmpty()) {
                graphics.item(stack, x + 1, y + 1);
                graphics.itemDecorations(client.font, stack, x + 1, y + 1);
            }
            graphics.fill(x, y, x + 7, y + 7, 0xD9000000);
            graphics.text(client.font, Component.literal(Integer.toString(slot + 1)),
                    x + 1, y, 0xFFFFD77A, false);
        }
    }
}
