package com.universalutilitybelt.client;

import com.universalutilitybelt.mixin.NeoForgeContainerScreenDebugAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Visual debugger for Trinkets' hover pop-out. It records GUI draw commands
 * submitted while the inventory screen is extracted, captures a non-hovered
 * baseline, and reports the extra draw commands and item icons that appear
 * when the vanilla Legs slot is hovered. This also works when the accessory
 * UI is rendered independently of the menu's slot list.
 */
public final class NeoForgeScreenVisualDebugTracker {
    private record SlotState(int index, int x, int y, String owner, String item) {
        String key() { return index + "|" + x + "|" + y + "|" + owner + "|" + item; }
    }

    private record DrawEvent(String kind, int x, int y, int width, int height, String detail) {}
    private record Bounds(int left, int top, int right, int bottom) {
        int width() { return Math.max(1, right - left); }
        int height() { return Math.max(1, bottom - top); }
    }

    private static final Map<Integer, SlotState> PREVIOUS = new LinkedHashMap<>();
    private static final List<DrawEvent> FRAME_DRAWS = new ArrayList<>();
    private static List<DrawEvent> BASELINE_DRAWS = List.of();
    private static InventoryScreen activeScreen;
    private static int baselineLeft = Integer.MIN_VALUE;
    private static int baselineTop = Integer.MIN_VALUE;
    private static boolean baselineReady;
    private static boolean frameActive;
    private static boolean overlayDrawing;
    private static String previousScreen = "";
    private static String lastPopupSignature = "";
    private static String popupStatus = "Move the mouse off Legs to capture a baseline.";
    private static Bounds popupBounds;
    private static List<DrawEvent> popupItems = List.of();
    private static int lastChangeFrame = -1;
    private static int frame;

    private NeoForgeScreenVisualDebugTracker() {}

    public static void reset() {
        BASELINE_DRAWS = List.of();
        baselineReady = false;
        baselineLeft = Integer.MIN_VALUE;
        baselineTop = Integer.MIN_VALUE;
        lastPopupSignature = "";
        popupBounds = null;
        popupItems = List.of();
        popupStatus = "Move the mouse off Legs to capture a baseline.";
        PREVIOUS.clear();
        previousScreen = "";
        FRAME_DRAWS.clear();
        frameActive = false;
        overlayDrawing = false;
    }

    /** Called at the start of InventoryScreen.extractRenderState. */
    public static void beginFrame(InventoryScreen screen) {
        if (!NeoForgeClientConfig.visualScreenTracking()) {
            frameActive = false;
            return;
        }
        if (activeScreen != screen) {
            reset();
            activeScreen = screen;
        }
        FRAME_DRAWS.clear();
        frameActive = true;
        overlayDrawing = false;
    }

    public static boolean isRecording() {
        return frameActive && !overlayDrawing && NeoForgeClientConfig.visualScreenTracking();
    }

    /** Called by GuiGraphicsExtractor mixins for each submitted visual element. */
    public static void recordDraw(GuiGraphicsExtractor graphics, String kind,
                                  int x, int y, int width, int height, String detail) {
        if (!isRecording()) return;
        float translateX = graphics.pose().m20;
        float translateY = graphics.pose().m21;
        int drawX = Math.round(x + translateX);
        int drawY = Math.round(y + translateY);
        int drawWidth = Math.abs(width);
        int drawHeight = Math.abs(height);
        if (width < 0) drawX += width;
        if (height < 0) drawY += height;
        FRAME_DRAWS.add(new DrawEvent(kind, drawX, drawY, drawWidth, drawHeight,
                detail == null ? "" : detail));
    }

    /** Called at the end of InventoryScreen.extractRenderState. */
    public static void render(InventoryScreen screen, GuiGraphicsExtractor graphics) {
        if (!NeoForgeClientConfig.visualScreenTracking() || !frameActive) {
            frameActive = false;
            return;
        }

        frame++;
        overlayDrawing = true;
        try {
            NeoForgeContainerScreenDebugAccess accessor = (NeoForgeContainerScreenDebugAccess) screen;
            int left = accessor.universalutilitybelt$debugLeft();
            int top = accessor.universalutilitybelt$debugTop();
            String screenName = screen.getClass().getSimpleName();

            List<SlotState> current = new ArrayList<>();
            List<Slot> slots = accessor.universalutilitybelt$debugMenu().slots;
            double mouseX = graphics.mouseX();
            double mouseY = graphics.mouseY();
            int hoveredIndex = -1;
            for (int i = 0; i < slots.size(); i++) {
                Slot slot = slots.get(i);
                ItemStack stack = slot.getItem();
                String owner = slot.getClass().getName() + " / " + slot.container.getClass().getName();
                String item = stack.isEmpty() ? "empty"
                        : BuiltInRegistries.ITEM.getKey(stack.getItem()) + " x" + stack.getCount();
                SlotState state = new SlotState(i, left + slot.x, top + slot.y, owner, item);
                current.add(state);
                if (slot.isActive() && mouseX >= left + slot.x && mouseX < left + slot.x + 16
                        && mouseY >= top + slot.y && mouseY < top + slot.y + 16) hoveredIndex = i;
            }

            boolean screenChanged = !screenName.equals(previousScreen);
            int changed = 0;
            for (SlotState state : current) {
                SlotState old = PREVIOUS.get(state.index());
                if (old == null || old.x() != state.x() || old.y() != state.y()
                        || !old.owner().equals(state.owner()) || !old.item().equals(state.item())) changed++;
            }
            if (screenChanged || changed > 0) {
                if (lastChangeFrame != frame) {
                    NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.INFO, "ScreenTrace",
                            screenName + " frame=" + frame + " slots=" + current.size()
                                    + " changed=" + changed + " hoveredSlot=" + hoveredIndex);
                    for (SlotState state : current) {
                        SlotState old = PREVIOUS.get(state.index());
                        boolean changedSlot = old == null || old.x() != state.x() || old.y() != state.y()
                                || !old.owner().equals(state.owner()) || !old.item().equals(state.item());
                        String owner = state.owner().toLowerCase();
                        if (changedSlot && (state.index() >= 46 || owner.contains("trinket")
                                || owner.contains("accessor"))) {
                            NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.INFO, "ScreenTrace",
                                    "slot #" + state.index() + " at (" + state.x() + "," + state.y()
                                            + ") type=" + state.owner() + " contents=" + state.item());
                        }
                    }
                    lastChangeFrame = frame;
                }
            }
            PREVIOUS.clear();
            for (SlotState state : current) PREVIOUS.put(state.index(), state);
            previousScreen = screenName;

            boolean legsHovered = hoveredIndex == 7;
            if (baselineReady && (baselineLeft != left || baselineTop != top)) {
                BASELINE_DRAWS = List.of();
                baselineReady = false;
                lastPopupSignature = "";
                popupBounds = null;
                popupItems = List.of();
                popupStatus = "Layout changed; move the mouse off Legs to recapture baseline.";
            }
            if (!baselineReady && !legsHovered) {
                BASELINE_DRAWS = List.copyOf(FRAME_DRAWS);
                baselineLeft = left;
                baselineTop = top;
                baselineReady = true;
                popupStatus = "Baseline captured (" + BASELINE_DRAWS.size() + " draw calls). Hover Legs.";
                NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.INFO, "ScreenTrace",
                        "visual baseline captured: draws=" + BASELINE_DRAWS.size()
                                + " gui=" + graphics.guiWidth() + "x" + graphics.guiHeight());
            }

            if (legsHovered && baselineReady) {
                List<DrawEvent> added = findAddedDraws(FRAME_DRAWS, BASELINE_DRAWS, left + 8, top + 44);
                popupBounds = boundsOf(added);
                popupItems = added.stream().filter(event -> event.kind().equals("item")).distinct().toList();
                String signature = added.toString();
                if (!signature.equals(lastPopupSignature)) {
                    lastPopupSignature = signature;
                    if (added.isEmpty()) {
                        popupStatus = "Legs hovered: no extra GUI draws detected.";
                        NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.INFO, "ScreenTrace",
                                "Legs hover produced no draw-call difference from baseline.");
                    } else {
                        popupStatus = "Legs pop-out: " + added.size() + " new draws, "
                                + popupItems.size() + " item icons"
                                + (popupBounds == null ? "" : " at [" + popupBounds.left() + ","
                                + popupBounds.top() + " .. " + popupBounds.right() + ","
                                + popupBounds.bottom() + "]");
                        NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.INFO, "ScreenTrace", popupStatus);
                        for (DrawEvent event : popupItems) {
                            NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.INFO, "ScreenTrace",
                                    "pop-out item " + event.detail() + " at (" + event.x() + "," + event.y() + ")");
                        }
                    }
                }
            } else if (!legsHovered) {
                lastPopupSignature = "";
            }

            // Slot geometry and semantic item state remain visible alongside the
            // draw-call diff, so menu-backed and render-only Trinkets slots can
            // be diagnosed in the same trace.
            int marked = 0;
            for (SlotState state : current) {
                String owner = state.owner().toLowerCase();
                boolean accessory = owner.contains("trinket") || owner.contains("accessor");
                boolean outsideVanilla = state.x() < left || state.x() >= left + 176
                        || state.y() < top || state.y() >= top + 166;
                boolean appendedSlot = state.index() >= 46;
                if (!accessory && !outsideVanilla && !appendedSlot && state.index() != hoveredIndex) continue;
                int x = state.x(), y = state.y();
                int color = state.index() == hoveredIndex ? 0xFFFFD34E
                        : accessory ? 0xFF66E0FF : appendedSlot ? 0xFFB68CFF : 0xFFFF9B55;
                graphics.fill(x - 2, y - 2, x + 18, y - 1, color);
                graphics.fill(x - 2, y + 17, x + 18, y + 18, color);
                graphics.fill(x - 2, y - 1, x - 1, y + 17, color);
                graphics.fill(x + 17, y - 1, x + 18, y + 17, color);
                String label = "#" + state.index() + " (" + x + "," + y + ") " + state.item();
                if (label.length() > 54) label = label.substring(0, 51) + "...";
                graphics.text(Minecraft.getInstance().font, Component.literal(label),
                        x + 20, y + 4, color, true);
                marked++;
            }

            if (popupBounds != null && legsHovered) {
                graphics.outline(popupBounds.left() - 2, popupBounds.top() - 2,
                        popupBounds.width() + 4, popupBounds.height() + 4, 0xFFFFD34E);
            }

            int panelBottom = popupItems.isEmpty() ? 58 : 88;
            graphics.fill(5, 5, 420, panelBottom, 0xC9000000);
            graphics.text(Minecraft.getInstance().font,
                    Component.literal("UUB SCREEN TRACE  [F7 toggle]"), 10, 9, 0xFFFFD34E, true);
            graphics.text(Minecraft.getInstance().font,
                    Component.literal("Mouse: " + graphics.mouseX() + "," + graphics.mouseY()
                            + "  Hovered slot: " + hoveredIndex + " (Legs = #7)"),
                    10, 21, 0xFFFFFFFF, true);
            graphics.text(Minecraft.getInstance().font,
                    Component.literal("Slots: " + current.size() + "  Changed: " + changed
                            + "  Marked: " + marked), 10, 33, 0xFF9FE8FF, true);
            graphics.text(Minecraft.getInstance().font, Component.literal(popupStatus),
                    10, 45, 0xFFFFD34E, true);
            for (int i = 0; i < Math.min(2, popupItems.size()); i++) {
                DrawEvent item = popupItems.get(i);
                graphics.text(Minecraft.getInstance().font,
                        Component.literal("Icon: " + item.detail() + " @ " + item.x() + "," + item.y()),
                        10, 58 + i * 12, 0xFF9FE8FF, true);
            }
        } finally {
            overlayDrawing = false;
            frameActive = false;
        }
    }

    private static List<DrawEvent> findAddedDraws(List<DrawEvent> current, List<DrawEvent> baseline,
                                                   int legsX, int legsY) {
        Map<DrawEvent, Integer> remaining = new HashMap<>();
        for (DrawEvent event : baseline) remaining.merge(event, 1, Integer::sum);
        List<DrawEvent> added = new ArrayList<>();
        int roiLeft = legsX - 104;
        int roiRight = legsX + 184;
        int roiTop = legsY - 46;
        int roiBottom = legsY + 112;
        for (DrawEvent event : current) {
            int count = remaining.getOrDefault(event, 0);
            if (count > 0) {
                remaining.put(event, count - 1);
                continue;
            }
            if (event.x() + event.width() < roiLeft || event.x() > roiRight
                    || event.y() + event.height() < roiTop || event.y() > roiBottom) continue;
            boolean vanillaLegsSlot = event.x() >= legsX - 2 && event.x() <= legsX + 2
                    && event.y() >= legsY - 2 && event.y() <= legsY + 2
                    && event.width() <= 20 && event.height() <= 20;
            if (!vanillaLegsSlot) added.add(event);
        }
        return added;
    }

    private static Bounds boundsOf(List<DrawEvent> events) {
        if (events.isEmpty()) return null;
        int left = Integer.MAX_VALUE, top = Integer.MAX_VALUE;
        int right = Integer.MIN_VALUE, bottom = Integer.MIN_VALUE;
        for (DrawEvent event : events) {
            left = Math.min(left, event.x());
            top = Math.min(top, event.y());
            right = Math.max(right, event.x() + event.width());
            bottom = Math.max(bottom, event.y() + event.height());
        }
        return new Bounds(left, top, right, bottom);
    }
}
