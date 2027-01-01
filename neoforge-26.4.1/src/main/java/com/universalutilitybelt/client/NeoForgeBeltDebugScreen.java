package com.universalutilitybelt.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeBeltMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.ArrayList;
import java.util.stream.Collectors;

/** Compact non-pausing developer diagnostics for NeoForge, matching the Fabric debug entry points. */
public final class NeoForgeBeltDebugScreen extends Screen {
    private final Screen parent;
    private enum Filter { ALL, ERRORS, WARNINGS, SUCCESS, BELT, INVENTORY, RADIAL }
    private Filter filter = Filter.ALL;
    private boolean paused;
    private boolean inventoryView;
    private boolean trackingView;
    private int trackingScrollOffset;
    private int scrollOffset;
    private int inventoryScrollOffset;
    private List<NeoForgeBeltDebugLog.Entry> pausedEntries = List.of();

    public NeoForgeBeltDebugScreen(Screen parent) {
        super(Component.literal("UTILITY BELT — DEVELOPER DEBUG"));
        this.parent = parent;
    }

    public Screen parent() { return parent; }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void onClose() {
        Minecraft.getInstance().gui.setScreen(parent);
    }

    private int panelLeft() { return (width - Math.min(850, Math.max(320, width - 24))) / 2; }
    private int panelTop() { return (height - Math.min(620, Math.max(300, height - 24))) / 2; }
    private int panelWidth() { return Math.min(850, Math.max(320, width - 24)); }
    private int panelHeight() { return Math.min(620, Math.max(300, height - 24)); }

    private void line(GuiGraphicsExtractor g, String text, int x, int y, int maxWidth, int color) {
        while (!text.isEmpty() && font.width(text) > maxWidth) text = text.substring(0, text.length() - 1);
        g.text(font, Component.literal(text), x, y, color, true);
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, String label, int fill) {
        g.fill(x, y, x + w, y + 23, fill);
        g.fill(x, y, x + w, y + 1, 0xFFB87232);
        line(g, label, x + 6, y + 7, w - 12, 0xFFFFFFFF);
    }

    private static String describe(ItemStack stack) {
        return stack.isEmpty() ? "empty" : stack.getHoverName().getString() + " x" + stack.getCount();
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int left = panelLeft(), top = panelTop(), panelW = panelWidth(), panelH = panelHeight();
        g.fill(left, top, left + panelW, top + panelH, 0xE8141110);
        g.fill(left, top, left + panelW, top + 2, 0xFFB87232);
        g.fill(left, top + panelH - 2, left + panelW, top + panelH, 0xFFB87232);
        int x = left + 12, max = panelW - 24;
        line(g, "UTILITY BELT — NEOFORGE DEVELOPER DEBUG", x, top + 10, max, 0xFFFFC46B);
        line(g, "F8 / Esc: close  •  I: inventory  •  T: slot tracking  •  S: live HUD  •  P pause  Ctrl+C copy  X clear",
                x, top + 26, max, 0xFFCCCCCC);
        int gap = 4, buttonY = top + 44, buttonW = (max - gap * 5) / 6;
        button(g, x, buttonY, buttonW, "Filter: " + filterLabel(), 0xFF51514B);
        button(g, x + buttonW + gap, buttonY, buttonW, paused ? "Resume" : "Pause", paused ? 0xFF725A2A : 0xFF424242);
        button(g, x + (buttonW + gap) * 2, buttonY, buttonW, "Copy Logs", 0xFF424242);
        button(g, x + (buttonW + gap) * 3, buttonY, buttonW, "Clear Logs", 0xFF613B38);
        button(g, x + (buttonW + gap) * 4, buttonY, buttonW, "Copy Server Log", 0xFF315B42);
        button(g, x + (buttonW + gap) * 5, buttonY, buttonW, "Updater", 0xFF315B42);
        Minecraft client = Minecraft.getInstance();
        Runtime runtime = Runtime.getRuntime();
        long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
        long maxMb = runtime.maxMemory() / (1024 * 1024);
        line(g, "Minecraft " + net.minecraft.SharedConstants.getCurrentVersion().name()
                + " • NeoForge • " + client.getFps() + " FPS • Java memory " + usedMb + " / " + maxMb + " MB",
                x, top + 69, max, 0xFF9DD7FF);
        if (trackingView) { renderTrackingView(g, x, top, max, panelH); return; }
        if (inventoryView) { renderInventoryView(g, client, x, top, max, panelH); return; }
        Player player = client.player;
        if (player == null) line(g, "No player is connected.", x, top + 91, max, 0xFFFF7777);
        else {
            line(g, "Screen: " + (client.gui.screen() == null ? "game" : client.gui.screen().getClass().getSimpleName())
                    + " • Menu: " + player.containerMenu.getClass().getSimpleName()
                    + " id=" + player.containerMenu.containerId, x, top + 88, max, 0xFFFFFFFF);
            line(g, "Cursor: " + describe(player.containerMenu.getCarried())
                    + " • Main hand: " + describe(player.getMainHandItem())
                    + " • Hotbar " + (player.getInventory().getSelectedSlot() + 1), x, top + 102, max, 0xFFFFFFFF);
            ItemStack beltStack = NeoForgeBeltMenu.findBeltStack(player);
            if (beltStack.isEmpty()) line(g, "Belt: not found in cursor, equipment, or player inventory", x, top + 120, max, 0xFFFF7777);
            else {
                NeoForgeBeltInventory belt = new NeoForgeBeltInventory(beltStack);
                line(g, "Belt: " + beltStack.getHoverName().getString() + " • Capacity " + belt.getContainerSize()
                        + "/9 • Power " + (NeoForgeClientConfig.beltEnabled() ? "ON" : "OFF")
                        + " • Right-Click Tools " + (NeoForgeClientConfig.beltToolUse() ? "ON" : "OFF")
                        + " • Spyglass " + (NeoForgeClientConfig.spyglass() ? "ON" : "OFF"),
                        x, top + 120, max, 0xFF8DFF9B);
                int columnW = (max - 12) / 3;
                for (int i = 0; i < 9; i++) {
                    int col = i % 3, row = i / 3;
                    boolean unlocked = i < belt.getContainerSize();
                    ItemStack stack = unlocked ? belt.getItem(i) : ItemStack.EMPTY;
                    line(g, (i + 1) + ": " + (unlocked ? describe(stack) : "LOCKED"),
                            x + col * (columnW + 6), top + 137 + row * 14, columnW,
                            !unlocked ? 0xFF777777 : stack.isEmpty() ? 0xFFAAAAAA : 0xFFFFFFFF);
                }
            }
            line(g, "Belt UUID: " + (beltStack.isEmpty() ? "none"
                    : com.universalutilitybelt.NeoForgeBorrowedToolManager.debugBeltIdentity(beltStack))
                    + " • Loans: " + com.universalutilitybelt.NeoForgeBorrowedToolManager.debugLoanCounts(player.getUUID()),
                    x, top + 176, max, 0xFFFFC46B);
            line(g, "Loan records: " + com.universalutilitybelt.NeoForgeBorrowedToolManager.debugLoanSummary(player.getUUID()),
                    x, top + 190, max, 0xFFFFFFFF);
            line(g, "Cursor loan: " + com.universalutilitybelt.NeoForgeBorrowedToolManager.debugLoanState(
                    player.getUUID(), player.containerMenu.getCarried(), beltStack), x, top + 204, max, 0xFF9DD7FF);
            line(g, "Main-hand loan: " + com.universalutilitybelt.NeoForgeBorrowedToolManager.debugLoanState(
                    player.getUUID(), player.getMainHandItem(), beltStack), x, top + 218, max, 0xFF9DD7FF);
        }
        int logY = top + 236;
        List<NeoForgeBeltDebugLog.Entry> current = entries();
        line(g, "LIVE BELT EVENT LOG • " + filterLabel() + (paused ? " • PAUSED" : " • FOLLOWING")
                + " • " + current.size() + " entries", x, logY, max, 0xFFFFC46B);
        int visible = Math.max(1, (top + panelH - 22 - (logY + 17)) / 13);
        int offset = Math.min(scrollOffset, Math.max(0, current.size() - 1));
        int end = Math.max(0, current.size() - offset), start = Math.max(0, end - visible);
        for (int i = end - 1, row = 0; i >= start; i--, row++) {
            NeoForgeBeltDebugLog.Entry entry = current.get(i);
            line(g, NeoForgeBeltDebugLog.format(entry), x, logY + 16 + row * 13, max, color(entry.level()));
        }
        if (current.isEmpty()) line(g, "No diagnostics match this filter.", x, logY + 16, max, 0xFFAAAAAA);
    }

    private void renderTrackingView(GuiGraphicsExtractor g, int x, int top, int max, int panelH) {
        int headingY = top + 88;
        line(g, "LIVE SLOT / SCREEN / BORROW TRACKING", x, headingY, max, 0xFFFFC46B);
        line(g, "Visual screen traces, slot geometry, borrowed-tool locations, and return events.",
                x, headingY + 16, max, 0xFFCCCCCC);
        List<NeoForgeBeltDebugLog.Entry> all = paused ? pausedEntries : NeoForgeBeltDebugLog.snapshotCombined();
        List<NeoForgeBeltDebugLog.Entry> rows = new ArrayList<>();
        for (NeoForgeBeltDebugLog.Entry entry : all) {
            String system = entry.system().toLowerCase(java.util.Locale.ROOT);
            if (system.contains("screen") || system.contains("slottrace") || system.contains("borrowtrace")
                    || system.contains("returntrace") || system.contains("containertrace")) rows.add(entry);
        }
        int listY = headingY + 38, rowHeight = 13;
        int visible = Math.max(1, (top + panelH - 24 - listY) / rowHeight);
        int maxOffset = Math.max(0, rows.size() - visible);
        trackingScrollOffset = Math.min(trackingScrollOffset, maxOffset);
        int start = trackingScrollOffset, end = Math.min(rows.size(), start + visible);
        if (rows.isEmpty()) line(g, "No slot or screen trace events recorded yet.", x, listY, max, 0xFFAAAAAA);
        for (int i = start; i < end; i++) {
            NeoForgeBeltDebugLog.Entry entry = rows.get(i);
            line(g, NeoForgeBeltDebugLog.format(entry), x, listY + (i - start) * rowHeight, max, color(entry.level()));
        }
        line(g, "Rows " + (rows.isEmpty() ? 0 : start + 1) + "-" + end + " / " + rows.size()
                + " • Scroll to inspect • T returns to event log", x, top + panelH - 16, max, 0xFFBBBBBB);
    }

    private void renderInventoryView(GuiGraphicsExtractor g, Minecraft client, int x, int top, int max, int panelH) {
        int bottom = top + panelH - 22, headingY = top + 88;
        line(g, "PLAYER INVENTORY CONTENTS • LIVE SNAPSHOT", x, headingY, max, 0xFFFFC46B);
        Player player = client.player;
        if (player == null) { line(g, "No player is connected.", x, headingY + 18, max, 0xFFFF7777); return; }
        line(g, "Menu: " + player.containerMenu.getClass().getSimpleName() + " id=" + player.containerMenu.containerId
                + " • Cursor: " + describe(player.containerMenu.getCarried()), x, headingY + 16, max, 0xFFCCCCCC);
        int gap = 14, columnW = (max - gap) / 2, leftX = x, rightX = x + columnW + gap;
        int listY = headingY + 48, rowHeight = 13, visible = Math.max(1, (bottom - listY) / rowHeight);
        line(g, "PLAYER SLOTS (scroll for all slots)", leftX, listY, columnW, 0xFF9DD7FF);
        line(g, "RECENT INVENTORY CHANGES" + (paused ? " • PAUSED" : " • LIVE"), rightX, listY, columnW, 0xFF9DD7FF);
        List<NeoForgeInventoryDebugTracker.SlotView> slots = NeoForgeInventoryDebugTracker.snapshot();
        int maxOffset = Math.max(0, slots.size() - visible);
        inventoryScrollOffset = Math.min(inventoryScrollOffset, maxOffset);
        int start = inventoryScrollOffset, end = Math.min(slots.size(), start + visible);
        if (slots.isEmpty()) line(g, "Waiting for player inventory snapshot…", leftX, listY + 16, columnW, 0xFFAAAAAA);
        for (int i = start, row = 0; i < end; i++, row++) {
            NeoForgeInventoryDebugTracker.SlotView slot = slots.get(i);
            line(g, slot.slot() + ": " + slot.contents(), leftX, listY + 16 + row * rowHeight,
                    columnW, slot.empty() ? 0xFF888888 : 0xFFFFFFFF);
        }
        List<NeoForgeBeltDebugLog.Entry> all = paused ? pausedEntries : NeoForgeBeltDebugLog.snapshotCombined();
        List<NeoForgeBeltDebugLog.Entry> changes = new ArrayList<>();
        for (NeoForgeBeltDebugLog.Entry entry : all)
            if (entry.system().equalsIgnoreCase("Inventory")) changes.add(entry);
        if (changes.isEmpty()) line(g, "No inventory changes observed yet.", rightX, listY + 16, columnW, 0xFFAAAAAA);
        else {
            int first = Math.max(0, changes.size() - visible);
            for (int i = changes.size() - 1, row = 0; i >= first; i--, row++) {
                NeoForgeBeltDebugLog.Entry entry = changes.get(i);
                line(g, entry.time() + " " + entry.message(), rightX, listY + 16 + row * rowHeight,
                        columnW, color(entry.level()));
            }
        }
        line(g, "Snapshot updates each client tick; changes include item, count, durability, components, cursor, and belt pouches.",
                x, bottom + 4, max, 0xFFBBBBBB);
    }

    private List<NeoForgeBeltDebugLog.Entry> entries() {
        List<NeoForgeBeltDebugLog.Entry> all = paused ? pausedEntries : NeoForgeBeltDebugLog.snapshotCombined();
        if (filter == Filter.ALL) return all;
        List<NeoForgeBeltDebugLog.Entry> selected = new ArrayList<>();
        for (NeoForgeBeltDebugLog.Entry entry : all) {
            boolean include = switch (filter) {
                case ERRORS -> entry.level() == NeoForgeBeltDebugLog.Level.ERROR;
                case WARNINGS -> entry.level() == NeoForgeBeltDebugLog.Level.WARNING;
                case SUCCESS -> entry.level() == NeoForgeBeltDebugLog.Level.SUCCESS;
                case BELT -> entry.system().equalsIgnoreCase("Belt");
                case INVENTORY -> entry.system().equalsIgnoreCase("Inventory");
                case RADIAL -> entry.system().equalsIgnoreCase("Radial");
                case ALL -> true;
            };
            if (include) selected.add(entry);
        }
        return selected;
    }

    private static int color(NeoForgeBeltDebugLog.Level level) {
        return switch (level) {
            case ERROR -> 0xFFFF7777;
            case WARNING -> 0xFFFFD45E;
            case SUCCESS -> 0xFF8DFF9B;
            case INFO -> 0xFFE6E6E6;
        };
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
        if (!paused) { pausedEntries = NeoForgeBeltDebugLog.snapshotCombined(); paused = true; }
        else { paused = false; pausedEntries = List.of(); scrollOffset = 0; }
    }

    private void copyLogs() {
        String text = entries().stream().map(NeoForgeBeltDebugLog::format).collect(Collectors.joining("\n"));
        Minecraft.getInstance().keyboardHandler.setClipboard(
                text.isBlank() ? "No Universal Utility Belt diagnostics match this filter." : text);
        NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.SUCCESS, "Debug", "Copied filtered in-memory logs to clipboard.");
    }

    private void copyServerLog() {
        Path latest = FMLPaths.GAMEDIR.get().resolve("logs").resolve("latest.log");
        try {
            if (!Files.isRegularFile(latest)) throw new IllegalStateException("logs/latest.log was not found.");
            Minecraft.getInstance().keyboardHandler.setClipboard(Files.readString(latest));
            NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.SUCCESS, "Debug", "Copied latest.log (includes integrated server messages) to clipboard.");
        } catch (Exception e) {
            NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.ERROR, "Debug",
                    e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!event.isLeftMouse()) return super.mouseClicked(event, doubleClick);
        int left = panelLeft() + 12, top = panelTop() + 44, max = panelWidth() - 24;
        int gap = 4, buttonW = (max - gap * 5) / 6;
        int relativeX = (int) event.x() - left;
        if (event.y() < top || event.y() >= top + 23) return super.mouseClicked(event, doubleClick);
        if (relativeX >= 0 && relativeX < buttonW) cycleFilter(1);
        else if (relativeX >= buttonW + gap && relativeX < (buttonW + gap) * 2) togglePause();
        else if (relativeX >= (buttonW + gap) * 2 && relativeX < (buttonW + gap) * 3) copyLogs();
        else if (relativeX >= (buttonW + gap) * 3 && relativeX < (buttonW + gap) * 4) {
            NeoForgeBeltDebugLog.clear(); pausedEntries = List.of(); paused = false; scrollOffset = 0;
        } else if (relativeX >= (buttonW + gap) * 4 && relativeX < (buttonW + gap) * 5) copyServerLog();
        else if (relativeX >= (buttonW + gap) * 5 && relativeX <= max)
            Minecraft.getInstance().gui.setScreen(new NeoForgeBeltUpdaterScreen(this));
        else return super.mouseClicked(event, doubleClick);
        return true;
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount != 0) {
            if (trackingView) {
                long count = (paused ? pausedEntries : NeoForgeBeltDebugLog.snapshotCombined()).stream()
                        .filter(e -> {
                            String system = e.system().toLowerCase(java.util.Locale.ROOT);
                            return system.contains("screen") || system.contains("slottrace")
                                    || system.contains("borrowtrace") || system.contains("returntrace")
                                    || system.contains("containertrace");
                        }).count();
                int visible = Math.max(1, (panelHeight() - 145) / 13);
                trackingScrollOffset = Math.max(0, Math.min(Math.max(0, (int) count - visible),
                        trackingScrollOffset + (verticalAmount < 0 ? 1 : -1) * 3));
            } else if (inventoryView) {
                int size = NeoForgeInventoryDebugTracker.snapshot().size();
                int visible = Math.max(1, (panelHeight() - 145) / 13);
                inventoryScrollOffset = Math.max(0, Math.min(Math.max(0, size - visible),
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
            boolean enabled = NeoForgeBeltDebugHud.toggle();
            NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.INFO, "DebugHUD",
                    enabled ? "Live HUD enabled; press F8 to reopen logs and S to hide." : "Live HUD hidden.");
            onClose(); return true;
        }
        if (event.key() == InputConstants.KEY_ESCAPE || event.key() == InputConstants.KEY_F8) { onClose(); return true; }
        if (event.key() == InputConstants.KEY_I) {
            inventoryView = !inventoryView; trackingView = false; inventoryScrollOffset = 0; return true;
        }
        if (event.key() == InputConstants.KEY_T) {
            trackingView = !trackingView; inventoryView = false; trackingScrollOffset = 0; return true;
        }
        if (event.key() == InputConstants.KEY_P) { togglePause(); return true; }
        if (event.key() == InputConstants.KEY_C && event.hasControlDown()) { copyLogs(); return true; }
        if (event.key() == InputConstants.KEY_X) {
            NeoForgeBeltDebugLog.clear(); pausedEntries = List.of(); paused = false; scrollOffset = 0; return true;
        }
        if (event.key() == InputConstants.KEY_LEFT) { cycleFilter(-1); return true; }
        if (event.key() == InputConstants.KEY_RIGHT) { cycleFilter(1); return true; }
        return super.keyPressed(event);
    }

}
