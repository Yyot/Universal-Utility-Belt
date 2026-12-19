package com.universalutilitybelt.client.screen;

import com.universalutilitybelt.client.BeltClientConfig;
import com.universalutilitybelt.client.BeltItemDepositClient;
import com.universalutilitybelt.client.UniversalUtilityBeltClient;
import com.universalutilitybelt.compat.AccessoryCompat;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Live, client-side diagnostics for belt contents and cursor-click handling. */
public final class BeltDebugScreen extends Screen {
    private final Screen parent;

    private record BeltSnapshot(String location, BeltInventory inventory) {}

    public BeltDebugScreen(Screen parent) {
        super(Component.literal("Utility Belt Debug"));
        this.parent = parent;
    }

    public Screen parent() {
        return parent;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public boolean keyReleased(KeyEvent event) {
        if (UniversalUtilityBeltClient.DEBUG_WINDOW != null
                && UniversalUtilityBeltClient.DEBUG_WINDOW.matches(event)) {
            Minecraft.getInstance().gui.setScreen(parent);
            return true;
        }
        return super.keyReleased(event);
    }

    private static BeltSnapshot findBelt(Minecraft client) {
        Player player = client.player;
        if (player == null) return null;

        ItemStack cursor = player.containerMenu.getCarried();
        if (!cursor.isEmpty() && cursor.getItem() instanceof UtilityBeltItem)
            return new BeltSnapshot("cursor", new BeltInventory(cursor));

        ItemStack equipped = AccessoryCompat.getEquippedBelt(player);
        if (!equipped.isEmpty() && equipped.getItem() instanceof UtilityBeltItem)
            return new BeltSnapshot("equipped in legs/belt", new BeltInventory(equipped));

        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof UtilityBeltItem)
                return new BeltSnapshot("player inventory slot " + i, new BeltInventory(stack));
        }
        return null;
    }

    private String fit(String text, int maxWidth) {
        if (font.width(text) <= maxWidth) return text;
        String suffix = "…";
        while (!text.isEmpty() && font.width(text + suffix) > maxWidth)
            text = text.substring(0, text.length() - 1);
        return text + suffix;
    }

    private void line(GuiGraphicsExtractor g, String text, int x, int y, int maxWidth, int color) {
        g.text(font, Component.literal(fit(text, maxWidth)), x, y, color, true);
    }

    private static String describe(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "empty";
        return stack.getHoverName().getString() + " x" + stack.getCount();
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int panelWidth = Math.min(620, Math.max(280, width - 24));
        int panelHeight = Math.min(340, Math.max(230, height - 24));
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        g.fill(left, top, left + panelWidth, top + panelHeight, 0xE8141110);
        g.fill(left, top, left + panelWidth, top + 2, 0xFFB87232);
        g.fill(left, top + panelHeight - 2, left + panelWidth, top + panelHeight, 0xFFB87232);

        int pad = 12;
        int x = left + pad;
        int max = panelWidth - pad * 2;
        line(g, "UTILITY BELT — LIVE DEBUG", x, top + 10, max, 0xFFFFC46B);
        line(g, "F8 / Esc: close  •  This screen does not pause the game", x, top + 26, max, 0xFFCCCCCC);

        Minecraft client = Minecraft.getInstance();
        Player player = client.player;
        if (player == null) {
            line(g, "No player is connected.", x, top + 52, max, 0xFFFF7777);
            return;
        }

        line(g, "Screen: " + (client.screen == null ? "game" : client.screen.getClass().getSimpleName()), x, top + 48, max, 0xFFFFFFFF);
        line(g, "Menu: " + player.containerMenu.getClass().getSimpleName()
                + "  id=" + player.containerMenu.containerId, x, top + 62, max, 0xFFFFFFFF);
        line(g, "Cursor: " + describe(player.containerMenu.getCarried()), x, top + 76, max, 0xFFFFFFFF);
        line(g, "Main hand: " + describe(player.getMainHandItem())
                + "  •  selected hotbar " + (player.getInventory().getSelectedSlot() + 1), x, top + 90, max, 0xFFFFFFFF);

        BeltSnapshot snapshot = findBelt(client);
        if (snapshot == null) {
            line(g, "Belt: not found in cursor, equipment, or player inventory", x, top + 108, max, 0xFFFF7777);
        } else {
            line(g, "Belt: " + snapshot.location(), x, top + 108, max, 0xFF8DFF9B);
            line(g, "Slots (empty slots are valid targets for right-click withdrawal):", x, top + 124, max, 0xFFFFC46B);
            int columnWidth = (max - 12) / 3;
            for (int i = 0; i < 9; i++) {
                int column = i % 3;
                int row = i / 3;
                int sx = x + column * (columnWidth + 6);
                int sy = top + 142 + row * 15;
                line(g, (i + 1) + ": " + describe(snapshot.inventory().getItem(i)),
                        sx, sy, columnWidth, snapshot.inventory().getItem(i).isEmpty() ? 0xFFAAAAAA : 0xFFFFFFFF);
            }
        }

        int eventY = top + panelHeight - 92;
        line(g, "Recent container click diagnostics (newest first):", x, eventY, max, 0xFFFFC46B);
        var events = BeltItemDepositClient.recentDebugEvents();
        if (events.isEmpty()) {
            line(g, "No belt click has been observed yet.", x, eventY + 15, max, 0xFFAAAAAA);
        } else {
            int count = Math.min(5, events.size());
            for (int i = 0; i < count; i++)
                line(g, events.get(i), x, eventY + 15 + i * 13, max, 0xFFE6E6E6);
        }
        String config = "Power " + onOff(BeltClientConfig.beltEnabled())
                + "  •  Tool use " + onOff(BeltClientConfig.beltToolUse())
                + "  •  Spyglass " + onOff(BeltClientConfig.spyglass());
        line(g, config, x, top + panelHeight - 16, max, 0xFFBBBBBB);
    }

    private static String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }
}
