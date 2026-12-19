package com.universalutilitybelt.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.universalutilitybelt.client.BeltClientConfig;
import com.universalutilitybelt.client.BeltDebugLog;
import com.universalutilitybelt.client.BeltItemDepositClient;
import com.universalutilitybelt.compat.AccessoryCompat;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Non-pausing developer diagnostics for belt state, live events, and client performance. */
public final class BeltDebugScreen extends Screen {
    private final Screen parent;
    private enum Filter { ALL, ERRORS, WARNINGS, SUCCESS, BELT }
    private Filter filter = Filter.ALL;
    private boolean paused;
    private int scrollOffset;
    private int lastEntryCount;
    private List<BeltDebugLog.Entry> pausedEntries = List.of();

    private record BeltSnapshot(String location, BeltInventory inventory) {}

    public BeltDebugScreen(Screen parent) {
        super(Component.literal("Utility Belt Debug"));
        this.parent = parent;
    }

    public Screen parent() { return parent; }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void onClose() {
        Minecraft.getInstance().gui.setScreen(parent);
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

    private int panelLeft() { return (width - Math.min(850, Math.max(320, width - 24))) / 2; }
    private int panelTop() { return (height - Math.min(620, Math.max(300, height - 24))) / 2; }
    private int panelWidth() { return Math.min(850, Math.max(320, width - 24)); }
    private int panelHeight() { return Math.min(620, Math.max(300, height - 24)); }

    private List<BeltDebugLog.Entry> entries() {
        List<BeltDebugLog.Entry> all = paused ? pausedEntries : BeltDebugLog.snapshot();
        if (filter == Filter.ALL) return all;
        List<BeltDebugLog.Entry> selected = new ArrayList<>();
        for (BeltDebugLog.Entry entry : all) {
            boolean include = switch (filter) {
                case ERRORS -> entry.level() == BeltDebugLog.Level.ERROR;
                case WARNINGS -> entry.level() == BeltDebugLog.Level.WARNING;
                case SUCCESS -> entry.level() == BeltDebugLog.Level.SUCCESS;
                case BELT -> entry.system().equalsIgnoreCase("Belt");
                case ALL -> true;
            };
            if (include) selected.add(entry);
        }
        return selected;
    }

    private static int color(BeltDebugLog.Level level) {
        return switch (level) {
            case ERROR -> 0xFFFF7777;
            case WARNING -> 0xFFFFD45E;
            case SUCCESS -> 0xFF8DFF9B;
            case INFO -> 0xFFE6E6E6;
        };
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int left = panelLeft(), top = panelTop(), panelW = panelWidth(), panelH = panelHeight();
        g.fill(left, top, left + panelW, top + panelH, 0xE8141110);
        g.fill(left, top, left + panelW, top + 2, 0xFFB87232);
        g.fill(left, top + panelH - 2, left + panelW, top + panelH, 0xFFB87232);

        int pad = 12, x = left + pad, max = panelW - pad * 2;
        line(g, "UTILITY BELT — DEVELOPER DEBUG", x, top + 10, max, 0xFFFFC46B);
        line(g, "F8 / Esc: close  •  Scroll: browse logs  •  P pause  C copy  X clear  ←/→ filter",
                x, top + 26, max, 0xFFCCCCCC);

        int buttonY = top + 44;
        int gap = 5;
        int buttonW = (max - gap * 3) / 4;
        drawButton(g, x, buttonY, buttonW, "Filter: " + filterLabel(), 0xFF51514B);
        drawButton(g, x + buttonW + gap, buttonY, buttonW, paused ? "Resume" : "Pause", paused ? 0xFF725A2A : 0xFF424242);
        drawButton(g, x + (buttonW + gap) * 2, buttonY, buttonW, "Copy Logs", 0xFF424242);
        drawButton(g, x + (buttonW + gap) * 3, buttonY, buttonW, "Clear Logs", 0xFF613B38);

        Minecraft client = Minecraft.getInstance();
        Runtime runtime = Runtime.getRuntime();
        long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
        long maxMb = runtime.maxMemory() / (1024 * 1024);
        line(g, "Performance: " + client.getFps() + " FPS  •  Java memory " + usedMb + " / " + maxMb + " MB",
                x, top + 69, max, 0xFF9DD7FF);

        Player player = client.player;
        if (player == null) {
            line(g, "No player is connected.", x, top + 91, max, 0xFFFF7777);
        } else {
            line(g, "Screen: " + (client.gui.screen() == null ? "game" : client.gui.screen().getClass().getSimpleName())
                    + "  •  Menu: " + player.containerMenu.getClass().getSimpleName()
                    + " id=" + player.containerMenu.containerId, x, top + 88, max, 0xFFFFFFFF);
            line(g, "Cursor: " + describe(player.containerMenu.getCarried())
                    + "  •  Main hand: " + describe(player.getMainHandItem())
                    + "  •  Hotbar " + (player.getInventory().getSelectedSlot() + 1), x, top + 102, max, 0xFFFFFFFF);

            BeltSnapshot snapshot = findBelt(client);
            if (snapshot == null) {
                line(g, "Belt: not found in cursor, equipment, or player inventory", x, top + 120, max, 0xFFFF7777);
            } else {
                line(g, "Belt: " + snapshot.location() + "  •  Tier: " + snapshot.inventory().getOwnerStack().getHoverName().getString() + "  •  Capacity: " + snapshot.inventory().getContainerSize() + "/9" + "  •  Power " + onOff(BeltClientConfig.beltEnabled())
                        + "  •  Tool use " + onOff(BeltClientConfig.beltToolUse())
                        + "  •  Spyglass " + onOff(BeltClientConfig.spyglass()), x, top + 120, max, 0xFF8DFF9B);
                int columnW = (max - 12) / 3;
                for (int i = 0; i < 9; i++) {
                    int col = i % 3, row = i / 3;
                    boolean unlocked = i < snapshot.inventory().getContainerSize();
                    ItemStack stack = unlocked ? snapshot.inventory().getItem(i) : ItemStack.EMPTY;
                    String slotText = unlocked ? describe(stack) : "LOCKED";
                    line(g, (i + 1) + ": " + slotText, x + col * (columnW + 6),
                            top + 137 + row * 14, columnW, !unlocked ? 0xFF777777 : stack.isEmpty() ? 0xFFAAAAAA : 0xFFFFFFFF);
                }
            }
        }

        int logY = top + 185;
        line(g, "LIVE BELT EVENT LOG  •  " + filterLabel() + (paused ? "  •  PAUSED" : "  •  FOLLOWING"),
                x, logY, max, 0xFFFFC46B);
        List<BeltDebugLog.Entry> current = entries();
        int visible = Math.max(1, (top + panelH - 28 - (logY + 17)) / 13);
        int offset = Math.min(scrollOffset, Math.max(0, current.size() - 1));
        int end = Math.max(0, current.size() - offset);
        int start = Math.max(0, end - visible);
        if (current.isEmpty()) {
            line(g, "No belt events yet. Open a container and interact with a belt to populate this log.",
                    x, logY + 16, max, 0xFFAAAAAA);
        } else {
            for (int i = end - 1, row = 0; i >= start; i--, row++) {
                BeltDebugLog.Entry entry = current.get(i);
                line(g, BeltDebugLog.format(entry), x, logY + 16 + row * 13, max, color(entry.level()));
            }
        }
        int count = paused ? pausedEntries.size() : BeltDebugLog.snapshot().size();
        if (paused && count > lastEntryCount) scrollOffset += count - lastEntryCount;
        lastEntryCount = count;
        line(g, "Recent click detail: " + (BeltItemDepositClient.recentDebugEvents().isEmpty()
                ? "none" : BeltItemDepositClient.recentDebugEvents().get(0)), x, top + panelH - 16, max, 0xFFBBBBBB);
    }

    private void drawButton(GuiGraphicsExtractor g, int x, int y, int w, String text, int fill) {
        g.fill(x, y, x + w, y + 18, fill);
        g.fill(x, y, x + w, y + 1, 0xFFB87232);
        line(g, text, x + 4, y + 5, w - 8, 0xFFFFFFFF);
    }

    private String filterLabel() {
        return switch (filter) {
            case ALL -> "ALL";
            case ERRORS -> "ERRORS";
            case WARNINGS -> "WARNINGS";
            case SUCCESS -> "SUCCESS";
            case BELT -> "SYSTEM: BELT";
        };
    }

    private void cycleFilter(int direction) {
        Filter[] values = Filter.values();
        filter = values[Math.floorMod(filter.ordinal() + direction, values.length)];
        scrollOffset = 0;
    }

    private void togglePause() {
        if (!paused) {
            pausedEntries = BeltDebugLog.snapshot();
            paused = true;
        } else {
            paused = false;
            pausedEntries = List.of();
            scrollOffset = 0;
        }
    }

    private void copyLogs() {
        StringBuilder text = new StringBuilder();
        for (BeltDebugLog.Entry entry : entries()) {
            if (!text.isEmpty()) text.append('\n');
            text.append(BeltDebugLog.format(entry));
        }
        Minecraft.getInstance().keyboardHandler.setClipboard(text.toString());
    }

    private void clearLogs() {
        BeltDebugLog.clear();
        pausedEntries = List.of();
        paused = false;
        scrollOffset = 0;
        lastEntryCount = 0;
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.isLeftMouse() && event.y() >= panelTop() + 44 && event.y() < panelTop() + 62) {
            int x = panelLeft() + 12;
            int max = panelWidth() - 24;
            int gap = 5, buttonW = (max - gap * 3) / 4;
            int relativeX = (int) event.x() - x;
            if (relativeX >= 0 && relativeX < buttonW) cycleFilter(1);
            else if (relativeX >= buttonW + gap && relativeX < buttonW * 2 + gap) togglePause();
            else if (relativeX >= (buttonW + gap) * 2 && relativeX < (buttonW + gap) * 3) copyLogs();
            else if (relativeX >= (buttonW + gap) * 3 && relativeX <= max) clearLogs();
            else return super.mouseClicked(event, doubleClick);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount != 0) {
            int size = entries().size();
            scrollOffset = Math.max(0, Math.min(Math.max(0, size - 1),
                    scrollOffset + (verticalAmount > 0 ? 1 : -1) * 3));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_P) { togglePause(); return true; }
        if (event.key() == InputConstants.KEY_C && event.hasControlDown()) { copyLogs(); return true; }
        if (event.key() == InputConstants.KEY_X) { clearLogs(); return true; }
        if (event.key() == InputConstants.KEY_LEFT) { cycleFilter(-1); return true; }
        if (event.key() == InputConstants.KEY_RIGHT) { cycleFilter(1); return true; }
        return super.keyPressed(event);
    }

    private static String onOff(boolean value) { return value ? "ON" : "OFF"; }
}
