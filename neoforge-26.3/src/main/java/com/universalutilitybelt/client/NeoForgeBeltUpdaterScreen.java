package com.universalutilitybelt.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** NeoForge updater controls, opened from the developer debug screen. */
public final class NeoForgeBeltUpdaterScreen extends Screen {
    private final Screen parent;

    public NeoForgeBeltUpdaterScreen(Screen parent) {
        super(Component.literal("Universal Utility Belt NeoForge Updater"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void onClose() {
        Minecraft.getInstance().gui.setScreen(parent);
    }

    private int panelLeft() { return (width - Math.min(720, Math.max(320, width - 24))) / 2; }
    private int panelTop() { return (height - Math.min(360, Math.max(250, height - 24))) / 2; }
    private int panelWidth() { return Math.min(720, Math.max(320, width - 24)); }

    private void line(GuiGraphicsExtractor g, String text, int x, int y, int color) {
        int max = panelWidth() - 28;
        while (!text.isEmpty() && font.width(text) > max) text = text.substring(0, text.length() - 1);
        g.text(font, Component.literal(text), x, y, color, true);
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, String label, int fill) {
        g.fill(x, y, x + w, y + 24, fill);
        g.fill(x, y, x + w, y + 1, 0xFFB87232);
        line(g, label, x + 7, y + 8, 0xFFFFFFFF);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        int left = panelLeft(), top = panelTop(), panelW = panelWidth();
        g.fill(left, top, left + panelW, top + 360, 0xE8141110);
        g.fill(left, top, left + panelW, top + 2, 0xFFB87232);
        g.fill(left, top + 358, left + panelW, top + 360, 0xFFB87232);

        int x = left + 14;
        line(g, "UNIVERSAL UTILITY BELT — NEOFORGE UPDATER", x, top + 14, 0xFFFFC46B);
        line(g, "Minecraft: " + SharedConstants.getCurrentVersion().name() + "  •  Loader: NeoForge",
                x, top + 38, 0xFF9DD7FF);
        line(g, "Installed: " + NeoForgeBeltUpdater.installedVersion(), x, top + 60, 0xFFFFFFFF);
        line(g, "Latest successful build: " + NeoForgeBeltUpdater.availableVersion(), x, top + 78, 0xFFFFFFFF);
        line(g, "Status: " + NeoForgeBeltUpdater.status(), x, top + 112, 0xFF8DFF9B);
        line(g, NeoForgeBeltUpdater.detail(), x, top + 132, 0xFFE0E0E0);

        int gap = 8;
        int buttonY = top + 202;
        int buttonW = (panelW - 28 - gap * 2) / 3;
        button(g, x, buttonY, buttonW,
                NeoForgeBeltUpdater.checking() ? "Checking…" : "Check Updates",
                NeoForgeBeltUpdater.checking() ? 0xFF555555 : 0xFF424242);
        button(g, x + buttonW + gap, buttonY, buttonW,
                NeoForgeBeltUpdater.downloading() ? "Downloading…" : "Download Update",
                NeoForgeBeltUpdater.downloading() || !NeoForgeBeltUpdater.updateReady()
                        ? 0xFF555555 : 0xFF315B42);
        button(g, x + (buttonW + gap) * 2, buttonY, buttonW, "Install & Restart",
                NeoForgeBeltUpdater.canRestartThroughModrinth() ? 0xFF725A2A : 0xFF555555);

        line(g, "Downloads are SHA-256 verified; installation starts after Minecraft closes.",
                x, top + 246, 0xFFBBBBBB);
        line(g, "The same Modrinth profile relaunches automatically after installation.", x, top + 264, 0xFFBBBBBB);
        line(g, "The active Modrinth profile is detected from its game directory.", x, top + 282, 0xFFBBBBBB);
        line(g, "Esc: back to Developer Debug", x, top + 322, 0xFFBBBBBB);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
        int left = panelLeft() + 14;
        int top = panelTop() + 202;
        int panelW = panelWidth() - 28;
        int gap = 8;
        int buttonW = (panelW - gap * 2) / 3;
        int relativeX = (int) event.x() - left;
        if (event.y() < top || event.y() >= top + 24)
            return super.mouseClicked(event, doubleClick);

        try {
            if (relativeX >= 0 && relativeX < buttonW) {
                NeoForgeBeltUpdater.checkForUpdates();
                return true;
            }
            if (relativeX >= buttonW + gap && relativeX < buttonW * 2 + gap) {
                NeoForgeBeltUpdater.downloadUpdate();
                return true;
            }
            if (relativeX >= (buttonW + gap) * 2 && relativeX <= panelW) {
                NeoForgeBeltUpdater.restartThroughModrinth();
                return true;
            }
        } catch (Exception e) {
            NeoForgeBeltUpdater.reportError(e.getMessage());
        }
        return true;
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}
