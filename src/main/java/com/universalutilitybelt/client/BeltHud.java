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

/** Minimal 3x3 belt HUD with an optional, persistent mouse-drag mode. */
public final class BeltHud {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("universalutilitybelt", "belt_inventory_hud");
    private static final int SIZE = 54;
    private static boolean dragging;
    private static boolean wasLeftDown;
    private static boolean leftMouseDown;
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

    /** Updated by MouseHandlerMixin because 26.4 no longer exposes button polling. */
    public static void setLeftMouseDown(boolean down) { leftMouseDown = down; }

    private static void tickDrag(Minecraft client) {
        if (!BeltClientConfig.beltHudEnabled() || !BeltClientConfig.beltHudDragEnabled()
                || client.player == null || client.level == null) {
            dragging = false;
            wasLeftDown = false;
            return;
        }

        double mouseX = client.mouseHandler.getScaledXPos(client.getWindow());
        double mouseY = client.mouseHandler.getScaledYPos(client.getWindow());
        boolean leftDown = leftMouseDown;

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
