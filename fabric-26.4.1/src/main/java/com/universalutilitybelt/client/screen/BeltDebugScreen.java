package com.universalutilitybelt.client.screen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Live diagnostic view for belt interactions and item-overlay rendering.
 * Open with F8. This screen only reads diagnostic snapshots; it does not
 * mutate inventory, belt, or menu state.
 */
public final class BeltDebugScreen extends Screen {
    private static final int MAX_EVENTS = 80;
    private static final ArrayDeque<String> EVENTS = new ArrayDeque<>();
    private static final ArrayDeque<String> SLOT_SNAPSHOT = new ArrayDeque<>();
    private static String lastInteraction = "No belt interaction recorded";
    private static String lastOverlay = "No overlay evaluation recorded";
    private static String currentContainer = "No container screen observed";

    public BeltDebugScreen() {
        super(Component.literal("Universal Utility Belt - Entity Tracking"));
    }

    public static synchronized void record(String event) {
        EVENTS.addLast(System.currentTimeMillis() + "  " + event);
        while (EVENTS.size() > MAX_EVENTS) EVENTS.removeFirst();
        lastInteraction = event;
    }

    public static synchronized void recordOverlay(String event) {
        lastOverlay = event;
        EVENTS.addLast(System.currentTimeMillis() + "  OVERLAY  " + event);
        while (EVENTS.size() > MAX_EVENTS) EVENTS.removeFirst();
    }

    public static synchronized void setContainerSnapshot(String screen, List<String> slots) {
        currentContainer = screen;
        SLOT_SNAPSHOT.clear();
        for (String slot : slots) {
            SLOT_SNAPSHOT.addLast(slot);
            if (SLOT_SNAPSHOT.size() >= 14) break;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        int x = 10;
        int y = 10;
        graphics.text(font, Component.literal("Universal Utility Belt - Entity Tracking (F8 / ESC)")
                .withStyle(s -> s.withColor(0xFFFFAA00)), x, y, 0xFFFFFFFF, true);
        y += 14;
        graphics.text(font, Component.literal("Container: " + currentContainer), x, y, 0xFFFFFFFF, false);
        y += 12;
        graphics.text(font, Component.literal("Last interaction: " + lastInteraction), x, y, 0xFFFFFFFF, false);
        y += 12;
        graphics.text(font, Component.literal("Last overlay decision: " + lastOverlay), x, y, 0xFFFFFFFF, false);
        y += 16;
        graphics.text(font, Component.literal("Visible slot snapshot").withStyle(s -> s.withColor(0xFFFFFF55)),
                x, y, 0xFFFFFFFF, false);
        y += 12;
        for (String slot : slotSnapshot()) {
            graphics.text(font, Component.literal(slot), x, y, 0xFFDDDDDD, false);
            y += 10;
            if (y > height - 90) break;
        }
        y = Math.max(y + 8, height - 82);
        graphics.text(font, Component.literal("Recent interaction / render events").withStyle(s -> s.withColor(0xFFFFFF55)),
                x, y, 0xFFFFFFFF, false);
        y += 12;
        List<String> events = eventSnapshot();
        int start = Math.max(0, events.size() - 6);
        for (int i = start; i < events.size() && y < height - 8; i++) {
            String line = events.get(i);
            if (line.length() > width - 20) line = line.substring(0, Math.max(0, width - 23)) + "...";
            graphics.text(font, Component.literal(line), x, y, 0xFFBBBBBB, false);
            y += 10;
        }
    }

    private static synchronized List<String> eventSnapshot() {
        return new ArrayList<>(EVENTS);
    }

    private static synchronized List<String> slotSnapshot() {
        return new ArrayList<>(SLOT_SNAPSHOT);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
