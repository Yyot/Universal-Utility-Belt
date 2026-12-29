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
import java.util.stream.Collectors;

/** Compact non-pausing developer diagnostics for NeoForge, matching the Fabric debug entry points. */
public final class NeoForgeBeltDebugScreen extends Screen {
    private final Screen parent;

    public NeoForgeBeltDebugScreen(Screen parent) {
        super(Component.literal("Utility Belt Developer Debug"));
        this.parent = parent;
    }

    public Screen parent() { return parent; }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void onClose() {
        Minecraft.getInstance().gui.setScreen(parent);
    }

    private int panelLeft() { return (width - Math.min(850, Math.max(320, width - 24))) / 2; }
    private int panelTop() { return (height - Math.min(520, Math.max(280, height - 24))) / 2; }
    private int panelWidth() { return Math.min(850, Math.max(320, width - 24)); }
    private int panelHeight() { return Math.min(520, Math.max(280, height - 24)); }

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

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        int left = panelLeft(), top = panelTop(), panelW = panelWidth(), panelH = panelHeight();
        g.fill(left, top, left + panelW, top + panelH, 0xE8141110);
        g.fill(left, top, left + panelW, top + 2, 0xFFB87232);
        g.fill(left, top + panelH - 2, left + panelW, top + panelH, 0xFFB87232);
        int x = left + 12, max = panelW - 24;

        line(g, "UTILITY BELT — NEOFORGE DEVELOPER DEBUG", x, top + 10, max, 0xFFFFC46B);
        line(g, "F8 / Esc: close  •  S: toggle live HUD  •  Export ZIP: local logs and diagnostics",
                x, top + 26, max, 0xFFCCCCCC);

        int gap = 5;
        int buttonY = top + 44;
        int buttonW = (max - gap * 4) / 5;
        button(g, x, buttonY, buttonW, "Copy Logs", 0xFF424242);
        button(g, x + (buttonW + gap), buttonY, buttonW, "Clear Logs", 0xFF613B38);
        button(g, x + (buttonW + gap) * 2, buttonY, buttonW, "Copy Server Log", 0xFF315B42);
        button(g, x + (buttonW + gap) * 3, buttonY, buttonW, "Export ZIP", 0xFF315B42);
        button(g, x + (buttonW + gap) * 4, buttonY, buttonW, "Updater", 0xFF315B42);

        Minecraft client = Minecraft.getInstance();
        Runtime runtime = Runtime.getRuntime();
        long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
        long maxMb = runtime.maxMemory() / (1024 * 1024);
        line(g, "Minecraft " + net.minecraft.SharedConstants.getCurrentVersion().name()
                + " • NeoForge • " + client.getFps() + " FPS • Java memory " + usedMb + " / " + maxMb + " MB",
                x, top + 76, max, 0xFF9DD7FF);

        Player player = client.player;
        if (player == null) {
            line(g, "No player is connected.", x, top + 100, max, 0xFFFF7777);
        } else {
            ItemStack beltStack = NeoForgeBeltMenu.findBeltStack(player);
            line(g, "Cursor: " + describe(player.containerMenu.getCarried())
                    + " • Main hand: " + describe(player.getMainHandItem())
                    + " • Hotbar " + (player.getInventory().getSelectedSlot() + 1),
                    x, top + 98, max, 0xFFFFFFFF);
            if (beltStack.isEmpty()) {
                line(g, "Belt: not found in equipment or player inventory.", x, top + 116, max, 0xFFFF7777);
            } else {
                NeoForgeBeltInventory belt = new NeoForgeBeltInventory(beltStack);
                line(g, "Belt: " + beltStack.getHoverName().getString() + " • Capacity "
                        + belt.getContainerSize() + "/9 • Right-Click Tools "
                        + (NeoForgeClientConfig.beltToolUse() ? "ON" : "OFF"),
                        x, top + 116, max, 0xFF8DFF9B);
                int columnW = (max - 12) / 3;
                for (int i = 0; i < 9; i++) {
                    int col = i % 3, row = i / 3;
                    boolean unlocked = i < belt.getContainerSize();
                    ItemStack stack = unlocked ? belt.getItem(i) : ItemStack.EMPTY;
                    line(g, (i + 1) + ": " + (unlocked ? describe(stack) : "LOCKED"),
                            x + col * (columnW + 6), top + 134 + row * 14, columnW,
                            !unlocked ? 0xFF777777 : stack.isEmpty() ? 0xFFAAAAAA : 0xFFFFFFFF);
                }
            }
            line(g, "Belt UUID: " + com.universalutilitybelt.NeoForgeBorrowedToolManager.debugBeltIdentity(beltStack)
                    + " • Loans: " + com.universalutilitybelt.NeoForgeBorrowedToolManager.debugLoanCounts(player.getUUID()),
                    x, top + 176, max, 0xFFFFC46B);
            line(g, "Loan records: " + com.universalutilitybelt.NeoForgeBorrowedToolManager.debugLoanSummary(player.getUUID()),
                    x, top + 190, max, 0xFFFFFFFF);
            line(g, "Cursor loan: " + com.universalutilitybelt.NeoForgeBorrowedToolManager.debugLoanState(
                    player.getUUID(), player.containerMenu.getCarried(), beltStack),
                    x, top + 204, max, 0xFF9DD7FF);
            line(g, "Main-hand loan: " + com.universalutilitybelt.NeoForgeBorrowedToolManager.debugLoanState(
                    player.getUUID(), player.getMainHandItem(), beltStack),
                    x, top + 218, max, 0xFF9DD7FF);
        }

        int logY = top + 236;
        line(g, "LIVE BELT EVENT LOG • " + NeoForgeBeltDebugLog.snapshotCombined().size() + " entries",
                x, logY, max, 0xFFFFC46B);
        List<NeoForgeBeltDebugLog.Entry> entries = NeoForgeBeltDebugLog.snapshotCombined();
        int visible = Math.max(1, (top + panelH - 22 - (logY + 17)) / 13);
        int start = Math.max(0, entries.size() - visible);
        for (int i = entries.size() - 1, row = 0; i >= start; i--, row++) {
            NeoForgeBeltDebugLog.Entry entry = entries.get(i);
            int color = switch (entry.level()) {
                case ERROR -> 0xFFFF7777;
                case WARNING -> 0xFFFFD45E;
                case SUCCESS -> 0xFF8DFF9B;
                case INFO -> 0xFFE6E6E6;
            };
            line(g, NeoForgeBeltDebugLog.format(entry), x, logY + 16 + row * 13, max, color);
        }
        if (entries.isEmpty())
            line(g, "No diagnostics yet. Borrow or return a tool, or check for an update.",
                    x, logY + 16, max, 0xFFAAAAAA);
    }

    private void copyLogs() {
        String text = NeoForgeBeltDebugLog.snapshotCombined().stream()
                .map(NeoForgeBeltDebugLog::format).collect(Collectors.joining("\n"));
        Minecraft.getInstance().keyboardHandler.setClipboard(text.isBlank() ? "No Universal Utility Belt diagnostics yet." : text);
        NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.SUCCESS, "Debug", "Copied in-memory logs to clipboard.");
    }

    private void exportLogs() {
        try {
            Path archive = NeoForgeBeltLogExporter.export();
            NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.SUCCESS, "Debug",
                    NeoForgeBeltLogExporter.status());
        } catch (Exception e) {
            NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.ERROR, "Debug",
                    "Diagnostic ZIP export failed: " + (e.getMessage() == null
                            ? e.getClass().getSimpleName() : e.getMessage()));
        }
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
        if (event.button() != 1) return super.mouseClicked(event, doubleClick);
        int left = panelLeft() + 12;
        int top = panelTop() + 44;
        int max = panelWidth() - 24;
        int gap = 5;
        int buttonW = (max - gap * 4) / 5;
        int relativeX = (int) event.x() - left;
        if (event.y() < top || event.y() >= top + 23)
            return super.mouseClicked(event, doubleClick);

        if (relativeX >= 0 && relativeX < buttonW) copyLogs();
        else if (relativeX >= buttonW + gap && relativeX < (buttonW + gap) * 2) NeoForgeBeltDebugLog.clear();
        else if (relativeX >= (buttonW + gap) * 2 && relativeX < (buttonW + gap) * 3) copyServerLog();
        else if (relativeX >= (buttonW + gap) * 3 && relativeX < (buttonW + gap) * 4) exportLogs();
        else if (relativeX >= (buttonW + gap) * 4 && relativeX <= max)
            Minecraft.getInstance().gui.setScreen(new NeoForgeBeltUpdaterScreen(this));
        else return super.mouseClicked(event, doubleClick);
        return true;
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_S) {
            boolean enabled = NeoForgeBeltDebugHud.toggle();
            NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.INFO, "DebugHUD",
                    enabled ? "Live HUD enabled; press F8 to reopen logs and S to hide."
                            : "Live HUD hidden.");
            onClose();
            return true;
        }
        if (event.key() == InputConstants.KEY_ESCAPE || event.key() == InputConstants.KEY_F8) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}
