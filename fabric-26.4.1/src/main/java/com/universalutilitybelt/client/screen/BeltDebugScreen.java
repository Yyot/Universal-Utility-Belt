package com.universalutilitybelt.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.universalutilitybelt.client.BeltClientConfig;
import com.universalutilitybelt.client.BeltDebugHud;
import com.universalutilitybelt.client.BeltDebugLog;
import com.universalutilitybelt.client.BeltItemDepositClient;
import com.universalutilitybelt.client.BeltLogExporter;
import com.universalutilitybelt.client.InventoryDebugTracker;
import com.universalutilitybelt.client.screen.BeltUpdaterScreen;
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
    private enum Filter { ALL, ERRORS, WARNINGS, SUCCESS, BELT, INVENTORY, RADIAL }
    private Filter filter = Filter.ALL;
    private boolean paused;
    private boolean inventoryView;
    private boolean trackingView;
    private int trackingScrollOffset;
    private int scrollOffset;
    private int inventoryScrollOffset;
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
                case INVENTORY -> entry.system().equalsIgnoreCase("Inventory");
                case RADIAL -> entry.system().equalsIgnoreCase("Radial");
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
        line(g, "F8 / Esc: close  •  I: inventory  •  T: slot tracking  •  S: live HUD  •  P pause  Ctrl+C copy  X clear",
                x, top + 26, max, 0xFFCCCCCC);

        int buttonY = top + 44;
        int gap = 5;
        int buttonW = (max - gap * 6) / 7;
        drawButton(g, x, buttonY, buttonW, "Filter: " + filterLabel(), 0xFF51514B);
        drawButton(g, x + buttonW + gap, buttonY, buttonW, paused ? "Resume" : "Pause", paused ? 0xFF725A2A : 0xFF424242);
        drawButton(g, x + (buttonW + gap) * 2, buttonY, buttonW, "Copy Logs", 0xFF424242);
        drawButton(g, x + (buttonW + gap) * 3, buttonY, buttonW, "Clear Logs", 0xFF613B38);
        drawButton(g, x + (buttonW + gap) * 4, buttonY, buttonW, "Export Logs", 0xFF315B42);
        drawButton(g, x + (buttonW + gap) * 5, buttonY, buttonW, "Copy Server Log", 0xFF315B42);
        drawButton(g, x + (buttonW + gap) * 6, buttonY, buttonW, "Updater", 0xFF315B42);

        Minecraft client = Minecraft.getInstance();
        Runtime runtime = Runtime.getRuntime();
        long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
        long maxMb = runtime.maxMemory() / (1024 * 1024);
        line(g, "Performance: " + client.getFps() + " FPS  •  Java memory " + usedMb + " / " + maxMb + " MB",
                x, top + 69, max, 0xFF9DD7FF);

        if (trackingView) {
            renderTrackingView(g, x, top, max, panelH);
            return;
        }
        if (inventoryView) {
            renderInventoryView(g, client, x, top, max, panelH);
            return;
        }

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

    private void renderTrackingView(GuiGraphicsExtractor g, int x, int top, int max, int panelH) {
        int headingY = top + 88;
        line(g, "TRINKETS SLOT / PLUS-INDICATOR TRACKING  •  LIVE", x, headingY, max, 0xFFFFC46B);
        line(g, "The yellow + is eligible only when the corresponding Trinkets group/type popup is visible.",
                x, headingY + 16, max, 0xFFCCCCCC);
        List<String> rows = BeltItemDepositClient.debugRenderSnapshot(parent);
        int listY = headingY + 38;
        int rowHeight = 13;
        int visible = Math.max(1, (top + panelH - 24 - listY) / rowHeight);
        int maxOffset = Math.max(0, rows.size() - visible);
        trackingScrollOffset = Math.min(trackingScrollOffset, maxOffset);
        int start = trackingScrollOffset;
        int end = Math.min(rows.size(), start + visible);
        if (rows.isEmpty()) {
            line(g, "No container slot state is available. Open inventory before opening this screen.",
                    x, listY, max, 0xFFAAAAAA);
            return;
        }
        for (int i = start; i < end; i++) {
            String row = rows.get(i);
            int color = row.contains("DRAW_PLUS=true") ? 0xFF8DFF9B
                    : row.contains("plusCandidate=true") && row.contains("expanded=false") ? 0xFFFFD45E
                    : row.contains("trinketsSlot=true") ? 0xFF9DD7FF : 0xFFE0E0E0;
            line(g, row, x, listY + (i - start) * rowHeight, max, color);
        }
        line(g, "Rows " + (rows.isEmpty() ? 0 : start + 1) + "-" + end + " / " + rows.size()
                + "  •  Scroll to inspect more slots  •  T returns to event log",
                x, top + panelH - 16, max, 0xFFBBBBBB);
    }

    private void renderInventoryView(GuiGraphicsExtractor g, Minecraft client, int x, int top, int max, int panelH) {
        int bottom = top + panelH - 22;
        int headingY = top + 88;
        line(g, "PLAYER INVENTORY CONTENTS  •  LIVE SNAPSHOT", x, headingY, max, 0xFFFFC46B);
        Player player = client.player;
        if (player == null) {
            line(g, "No player is connected.", x, headingY + 18, max, 0xFFFF7777);
            return;
        }

        line(g, "Menu: " + player.containerMenu.getClass().getSimpleName()
                + " id=" + player.containerMenu.containerId
                + "  •  Cursor: " + describe(player.containerMenu.getCarried()),
                x, headingY + 16, max, 0xFFCCCCCC);

        int gap = 14;
        int columnW = (max - gap) / 2;
        int leftX = x;
        int rightX = x + columnW + gap;
        int listY = headingY + 48;
        int rowHeight = 13;
        int visible = Math.max(1, (bottom - listY) / rowHeight);

        line(g, "PLAYER SLOTS (scroll for all slots)", leftX, listY, columnW, 0xFF9DD7FF);
        line(g, "RECENT INVENTORY CHANGES" + (paused ? "  •  PAUSED" : "  •  LIVE"),
                rightX, listY, columnW, 0xFF9DD7FF);

        List<InventoryDebugTracker.SlotView> slots = InventoryDebugTracker.snapshot();
        int maxOffset = Math.max(0, slots.size() - visible);
        inventoryScrollOffset = Math.min(inventoryScrollOffset, maxOffset);
        int start = inventoryScrollOffset;
        int end = Math.min(slots.size(), start + visible);
        if (slots.isEmpty()) {
            line(g, "Waiting for player inventory snapshot…", leftX, listY + 16, columnW, 0xFFAAAAAA);
        } else {
            for (int i = start, row = 0; i < end; i++, row++) {
                InventoryDebugTracker.SlotView slot = slots.get(i);
                line(g, slot.slot() + ": " + slot.contents(), leftX, listY + 16 + row * rowHeight,
                        columnW, slot.empty() ? 0xFF888888 : 0xFFFFFFFF);
            }
        }

        List<BeltDebugLog.Entry> all = paused ? pausedEntries : BeltDebugLog.snapshot();
        List<BeltDebugLog.Entry> changes = new ArrayList<>();
        for (BeltDebugLog.Entry entry : all) {
            if (entry.system().equalsIgnoreCase("Inventory")) changes.add(entry);
        }
        if (changes.isEmpty()) {
            line(g, "No inventory changes observed yet.", rightX, listY + 16, columnW, 0xFFAAAAAA);
        } else {
            int first = Math.max(0, changes.size() - visible);
            for (int i = changes.size() - 1, row = 0; i >= first; i--, row++) {
                BeltDebugLog.Entry entry = changes.get(i);
                line(g, entry.time() + " " + entry.message(), rightX, listY + 16 + row * rowHeight,
                        columnW, color(entry.level()));
            }
        }
        line(g, "Snapshot updates each client tick. Changes include item, count, durability, component, cursor, and belt pouch updates.",
                x, bottom + 4, max, 0xFFBBBBBB);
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
            case INVENTORY -> "SYSTEM: INVENTORY";
            case RADIAL -> "SYSTEM: RADIAL";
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

    private void copyServerLog() {
        try {
            java.nio.file.Path log = net.fabricmc.loader.api.FabricLoader.getInstance()
                    .getGameDir().resolve("logs/latest.log");
            if (!java.nio.file.Files.isRegularFile(log)) {
                throw new java.io.IOException("Minecraft logs/latest.log was not found.");
            }
            String contents = java.nio.file.Files.readString(log, java.nio.charset.StandardCharsets.UTF_8);
            Minecraft.getInstance().keyboardHandler.setClipboard(contents);
            BeltDebugLog.add(BeltDebugLog.Level.SUCCESS, "Debug",
                    "Copied the complete Minecraft latest.log (including integrated server messages) to the clipboard.");
        } catch (Exception e) {
            BeltDebugLog.add(BeltDebugLog.Level.ERROR, "Debug",
                    "Could not copy Minecraft server log: " + e.getMessage());
        }
    }

    private void exportLogs() {
        try {
            java.nio.file.Path archive = BeltLogExporter.export();
            Minecraft.getInstance().keyboardHandler.setClipboard(archive.toString());
            new ProcessBuilder("explorer.exe", "/select,", archive.toString()).start();
            BeltDebugLog.add(BeltDebugLog.Level.SUCCESS, "Debug",
                    "Diagnostic ZIP created locally; its path was copied to the clipboard.");
        } catch (Exception e) {
            BeltDebugLog.add(BeltDebugLog.Level.ERROR, "Debug",
                    "Could not export diagnostic logs: " + e.getMessage());
        }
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
            int gap = 5, buttonW = (max - gap * 6) / 7;
            int relativeX = (int) event.x() - x;
            if (relativeX >= 0 && relativeX < buttonW) cycleFilter(1);
            else if (relativeX >= buttonW + gap && relativeX < buttonW * 2 + gap) togglePause();
            else if (relativeX >= (buttonW + gap) * 2 && relativeX < (buttonW + gap) * 3) copyLogs();
            else if (relativeX >= (buttonW + gap) * 3 && relativeX < (buttonW + gap) * 4) clearLogs();
            else if (relativeX >= (buttonW + gap) * 4 && relativeX < (buttonW + gap) * 5)
                exportLogs();
            else if (relativeX >= (buttonW + gap) * 5 && relativeX < (buttonW + gap) * 6)
                copyServerLog();
            else if (relativeX >= (buttonW + gap) * 6 && relativeX <= max)
                Minecraft.getInstance().gui.setScreen(new BeltUpdaterScreen(this));
            else return super.mouseClicked(event, doubleClick);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount != 0) {
            if (trackingView) {
                int size = BeltItemDepositClient.debugRenderSnapshot(parent).size();
                int visible = Math.max(1, (panelHeight() - 145) / 13);
                trackingScrollOffset = Math.max(0, Math.min(Math.max(0, size - visible),
                        trackingScrollOffset + (verticalAmount < 0 ? 1 : -1) * 3));
            } else if (inventoryView) {
                int size = InventoryDebugTracker.snapshot().size();
                inventoryScrollOffset = Math.max(0, Math.min(Math.max(0, size - 1),
                        inventoryScrollOffset + (verticalAmount < 0 ? 1 : -1) * 3));
            } else {
                int size = entries().size();
                scrollOffset = Math.max(0, Math.min(Math.max(0, size - 1),
                        scrollOffset + (verticalAmount > 0 ? 1 : -1) * 3));
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_S) {
            boolean enabled = BeltDebugHud.toggle();
            Minecraft client = Minecraft.getInstance();
            client.gui.setScreen(null);
            BeltDebugLog.add(BeltDebugLog.Level.SUCCESS, "Debug",
                    enabled ? "Live HUD enabled; press F8 to reopen logs, then S to hide."
                            : "Live HUD disabled.");
            return true;
        }
        if (event.key() == InputConstants.KEY_I) {
            inventoryView = !inventoryView;
            trackingView = false;
            inventoryScrollOffset = 0;
            return true;
        }
        if (event.key() == InputConstants.KEY_T) {
            trackingView = !trackingView;
            inventoryView = false;
            trackingScrollOffset = 0;
            return true;
        }
        if (event.key() == InputConstants.KEY_P) { togglePause(); return true; }
        if (event.key() == InputConstants.KEY_C && event.hasControlDown()) { copyLogs(); return true; }
        if (event.key() == InputConstants.KEY_X) { clearLogs(); return true; }
        if (event.key() == InputConstants.KEY_LEFT) { cycleFilter(-1); return true; }
        if (event.key() == InputConstants.KEY_RIGHT) { cycleFilter(1); return true; }
        return super.keyPressed(event);
    }

    private static String onOff(boolean value) { return value ? "ON" : "OFF"; }
}
