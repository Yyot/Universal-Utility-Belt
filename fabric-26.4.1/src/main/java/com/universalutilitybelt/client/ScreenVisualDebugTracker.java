package com.universalutilitybelt.client;

import com.universalutilitybelt.mixin.AbstractContainerScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Live inventory-screen slot tracer. Slot positions are converted from menu-local
 * coordinates to actual GUI screen coordinates, and additions/removals as well
 * as item/position changes are recorded.
 *
 * This is menu/render-layout instrumentation, not raw framebuffer pixel diff:
 * a Trinkets pop-out that is drawn without menu Slot objects will not appear as
 * a semantic slot here.
 */
public final class ScreenVisualDebugTracker {
    private record SlotState(int index, int x, int y, int localX, int localY, String owner, String item) {}

    private static final Map<Integer, SlotState> PREVIOUS = new LinkedHashMap<>();
    private static String previousScreen = "";
    private static int frame;

    private ScreenVisualDebugTracker() {}

    public static void render(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics) {
        if (!BeltClientConfig.visualScreenTracking()) {
            PREVIOUS.clear();
            previousScreen = "";
            return;
        }

        frame++;
        AbstractContainerScreenAccessor accessor = (AbstractContainerScreenAccessor) screen;
        int left = accessor.universalutilitybelt$leftPos();
        int top = accessor.universalutilitybelt$topPos();
        double mouseX = accessor.universalutilitybelt$getMouseX();
        double mouseY = accessor.universalutilitybelt$getMouseY();
        String screenName = screen.getClass().getSimpleName();

        List<SlotState> current = new ArrayList<>();
        List<Slot> slots = accessor.universalutilitybelt$getMenu().slots;
        Slot hovered = accessor.universalutilitybelt$getHoveredSlot();
        int hoveredIndex = -1;
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            ItemStack stack = slot.getItem();
            String owner = slot.getClass().getName() + " / " + slot.container.getClass().getName();
            String item = stack.isEmpty() ? "empty"
                    : BuiltInRegistries.ITEM.getKey(stack.getItem()) + " x" + stack.getCount();
            SlotState state = new SlotState(i, left + slot.x, top + slot.y,
                    slot.x, slot.y, owner, item);
            current.add(state);
            if (slot == hovered) hoveredIndex = i;
        }

        Map<Integer, SlotState> now = new LinkedHashMap<>();
        for (SlotState state : current) now.put(state.index(), state);
        int changed = 0;
        List<String> changes = new ArrayList<>();
        for (SlotState state : current) {
            SlotState old = PREVIOUS.get(state.index());
            if (old == null || old.x() != state.x() || old.y() != state.y()
                    || !old.owner().equals(state.owner()) || !old.item().equals(state.item())) {
                changed++;
                changes.add("slot #" + state.index() + " gui=(" + state.x() + "," + state.y()
                        + ") local=(" + state.localX() + "," + state.localY() + ") "
                        + state.owner() + " contents=" + state.item());
            }
        }
        int removed = 0;
        for (SlotState old : PREVIOUS.values()) {
            if (!now.containsKey(old.index())) {
                removed++;
                changes.add("slot #" + old.index() + " removed from menu (last gui="
                        + old.x() + "," + old.y() + " contents=" + old.item() + ")");
            }
        }

        boolean screenChanged = !screenName.equals(previousScreen);
        if (screenChanged || changed > 0 || removed > 0) {
            BeltDebugLog.add(BeltDebugLog.Level.INFO, "ScreenTrace",
                    screenName + " frame=" + frame + " slots=" + current.size()
                            + " added/changed=" + changed + " removed=" + removed
                            + " mouse=(" + Math.round(mouseX) + "," + Math.round(mouseY)
                            + ") hoveredSlot=" + hoveredIndex);
            for (String change : changes) {
                BeltDebugLog.add(BeltDebugLog.Level.INFO, "ScreenTrace", change);
            }
        }

        PREVIOUS.clear();
        PREVIOUS.putAll(now);
        previousScreen = screenName;

        int marked = 0;
        for (SlotState state : current) {
            String owner = state.owner().toLowerCase(Locale.ROOT);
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
            String label = "#" + state.index() + " " + state.item();
            if (label.length() > 54) label = label.substring(0, 51) + "...";
            graphics.text(Minecraft.getInstance().font,
                    net.minecraft.network.chat.Component.literal(label), x + 20, y + 4, color, true);
            marked++;
        }

        graphics.fill(5, 5, 360, 55, 0xB9000000);
        graphics.text(Minecraft.getInstance().font,
                net.minecraft.network.chat.Component.literal("UUB SCREEN TRACE  [F7 toggle]"),
                10, 9, 0xFFFFD34E, true);
        graphics.text(Minecraft.getInstance().font,
                net.minecraft.network.chat.Component.literal("Screen: " + screenName + "  Hovered slot: " + hoveredIndex),
                10, 21, 0xFFFFFFFF, true);
        graphics.text(Minecraft.getInstance().font,
                net.minecraft.network.chat.Component.literal("Mouse: " + Math.round(mouseX) + "," + Math.round(mouseY)
                        + "  Slots: " + current.size() + "  Changed: " + changed + "  Removed: " + removed),
                10, 32, 0xFF9FE8FF, true);
        graphics.text(Minecraft.getInstance().font,
                net.minecraft.network.chat.Component.literal("Marked slots: " + marked + "  Purple = appended  Cyan = accessory class"),
                10, 43, 0xFFB9B9B9, true);
    }
}
