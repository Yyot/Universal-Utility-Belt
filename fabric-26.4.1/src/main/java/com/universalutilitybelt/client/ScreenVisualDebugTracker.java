package com.universalutilitybelt.client;

import com.universalutilitybelt.mixin.AbstractContainerScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * On-screen diagnostic for dynamic accessory pop-outs. It compares the rendered
 * container slot layout frame-to-frame and labels accessory/overflow slots with
 * their screen coordinates and actual ItemStack contents.
 */
public final class ScreenVisualDebugTracker {
    private record SlotState(int index, int x, int y, String owner, String item) {
        String key() { return index + "|" + x + "|" + y + "|" + owner + "|" + item; }
    }

    private static final Map<Integer, SlotState> PREVIOUS = new LinkedHashMap<>();
    private static String previousScreen = "";
    private static int lastChangeFrame = -1;
    private static int frame;

    private ScreenVisualDebugTracker() {}

    public static void render(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics) {
        if (!BeltClientConfig.visualScreenTracking()) return;
        frame++;
        AbstractContainerScreenAccessor accessor = (AbstractContainerScreenAccessor) screen;
        int left = accessor.universalutilitybelt$leftPos();
        int top = accessor.universalutilitybelt$topPos();
        String screenName = screen.getClass().getSimpleName();

        List<SlotState> current = new ArrayList<>();
        List<Slot> slots = accessor.universalutilitybelt$getMenu().slots;
        Slot hovered = accessor.universalutilitybelt$getHoveredSlot();
        int hoveredIndex = -1;
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            ItemStack stack = slot.getItem();
            String owner = slot.getClass().getName() + " / " + slot.container.getClass().getName();
            String item = stack.isEmpty() ? "empty" : stack.getItem().toString() + " x" + stack.getCount();
            SlotState state = new SlotState(i, slot.x, slot.y, owner, item);
            current.add(state);
            if (slot == hovered) hoveredIndex = i;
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
                BeltDebugLog.add(BeltDebugLog.Level.INFO, "ScreenTrace",
                        screenName + " frame=" + frame + " slots=" + current.size()
                                + " changed=" + changed + " hoveredSlot=" + hoveredIndex);
                for (SlotState state : current) {
                    SlotState old = PREVIOUS.get(state.index());
                    boolean changedSlot = old == null || old.x() != state.x() || old.y() != state.y()
                            || !old.owner().equals(state.owner()) || !old.item().equals(state.item());
                    if (changedSlot && (state.index() >= 46 || state.owner().toLowerCase().contains("trinket")
                            || state.owner().toLowerCase().contains("accessor"))) {
                        BeltDebugLog.add(BeltDebugLog.Level.INFO, "ScreenTrace",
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

        // The vanilla inventory panel is 176x166. Slots outside it, plus slots
        // whose backing container is supplied by an accessory mod, are the
        // likely dynamically expanded Trinkets pop-out entries.
        int marked = 0;
        for (SlotState state : current) {
            boolean accessory = state.owner().toLowerCase().contains("trinket")
                    || state.owner().toLowerCase().contains("accessor");
            boolean outsideVanilla = state.x() < left || state.x() >= left + 176
                    || state.y() < top || state.y() >= top + 166;
            boolean appendedSlot = state.index() >= 46;
            if (!accessory && !outsideVanilla && !appendedSlot && state.index() != hoveredIndex) continue;
            int x = state.x(), y = state.y();
            int color = state.index() == hoveredIndex ? 0xFFFFD34E : accessory ? 0xFF66E0FF : appendedSlot ? 0xFFB68CFF : 0xFFFF9B55;
            graphics.fill(x - 2, y - 2, x + 18, y - 1, color);
            graphics.fill(x - 2, y + 17, x + 18, y + 18, color);
            graphics.fill(x - 2, y - 1, x - 1, y + 17, color);
            graphics.fill(x + 17, y - 1, x + 18, y + 17, color);
            String label = "#" + state.index() + " (" + x + "," + y + ") " + state.item();
            if (label.length() > 54) label = label.substring(0, 51) + "...";
            graphics.text(Minecraft.getInstance().font, net.minecraft.network.chat.Component.literal(label),
                    x + 20, y + 4, color, true);
            marked++;
        }

        graphics.fill(5, 5, 330, 43, 0xB9000000);
        graphics.text(Minecraft.getInstance().font,
                net.minecraft.network.chat.Component.literal("UUB SCREEN TRACE  [F7 toggle]"), 10, 9, 0xFFFFD34E, true);
        graphics.text(Minecraft.getInstance().font,
                net.minecraft.network.chat.Component.literal("Screen: " + screenName + "  Mouse slot: " + hoveredIndex), 10, 21, 0xFFFFFFFF, true);
        graphics.text(Minecraft.getInstance().font,
                net.minecraft.network.chat.Component.literal("Slots: " + current.size() + "  Changed this frame: " + changed + "  Marked: " + marked),
                10, 32, 0xFF9FE8FF, true);
    }
}
