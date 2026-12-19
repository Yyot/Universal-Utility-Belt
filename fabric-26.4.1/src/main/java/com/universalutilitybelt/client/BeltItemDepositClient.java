package com.universalutilitybelt.client;

import com.universalutilitybelt.inventory.BeltDeposit;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.client.BeltDebugLog;
import com.universalutilitybelt.item.UtilityBeltItem;
import com.universalutilitybelt.mixin.AbstractContainerScreenAccessor;
import com.universalutilitybelt.network.DepositOntoBeltPayload;
import com.universalutilitybelt.network.StoreFromSlotPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.List;

/**
 * Click a tool onto a belt item, wherever the belt sits (inventory, chest, equipped slot):
 * left-clicking a belt with a depositable item on the cursor stores it in the belt, and a small
 * "+" appears in the belt's top-right corner while that is possible.
 * Creative catalog interactions with a held stack are blocked because those slots and cursor are client-side only.
 */
public final class BeltItemDepositClient {
    private static final ArrayDeque<String> RECENT_DEBUG_EVENTS = new ArrayDeque<>();
    private static final int DEBUG_EVENT_LIMIT = 12;
    private static String lastOverlaySignature = "";

    private BeltItemDepositClient() {}

    public static List<String> recentDebugEvents() {
        return List.copyOf(RECENT_DEBUG_EVENTS);
    }

    private static void recordDebugEvent(String message) {
        RECENT_DEBUG_EVENTS.addFirst(LocalTime.now().withNano(0) + "  " + message);
        while (RECENT_DEBUG_EVENTS.size() > DEBUG_EVENT_LIMIT) RECENT_DEBUG_EVENTS.removeLast();
        String lower = message.toLowerCase(java.util.Locale.ROOT);
        BeltDebugLog.Level level = lower.contains("server confirmed")
                ? BeltDebugLog.Level.SUCCESS
                : lower.contains("server rejected") || lower.contains("not intercepted")
                    ? BeltDebugLog.Level.WARNING : BeltDebugLog.Level.INFO;
        BeltDebugLog.add(level, "Belt", message);
    }

    /** Records the authoritative result returned by the server for any belt transfer. */
    public static void recordServerDepositResult(int slotIndex, int movedCount) {
        if (movedCount > 0) {
            recordDebugEvent("server confirmed belt transfer from slot " + slotIndex
                    + ": moved " + movedCount + " item(s)");
        } else {
            recordDebugEvent("server rejected belt transfer from slot " + slotIndex
                    + ": moved 0 items (stale slot, cursor, eligibility, or capacity check failed)");
        }
    }

    private static String describe(ItemStack stack) {
        return stack.isEmpty() ? "empty" : stack.getHoverName().getString() + " x" + stack.getCount();
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof CreativeModeInventoryScreen creative) {
                // The creative item picker has client-side-only catalog slots and cursor state.
                // Let vanilla handle unrelated clicks, but stop belt swaps/deposits there; use
                // the server-backed belt menu for belt transfers instead.
                ScreenMouseEvents.allowMouseClick(screen).register((clickedScreen, event) -> {
                    if (!event.isLeftMouse() && !event.isRightMouse()) return true;
                    Slot slot = slotAt(creative, event.x(), event.y());
                    if (slot == null) return true;
                    ItemStack carried = creative.getMenu().getCarried();
                    ItemStack target = slot.getItem();
                    boolean beltOnCursor = carried.getItem() instanceof UtilityBeltItem;
                    boolean beltOnSlot = target.getItem() instanceof UtilityBeltItem;
                    if ((beltOnCursor && !target.isEmpty()) || (beltOnSlot && !carried.isEmpty())) {
                        BeltDebugLog.add(BeltDebugLog.Level.WARNING, "Belt",
                                "Creative inventory belt interaction blocked; use the server-backed Belt menu.");
                        return false;
                    }
                    return true;
                });
                return;
            }
            if (!(screen instanceof AbstractContainerScreen<?> container)) return;

            ScreenMouseEvents.allowMouseClick(screen).register((clickedScreen, event) -> {
                boolean left = event.isLeftMouse();
                boolean right = event.isRightMouse();
                if (!left && !right) return true;
                AbstractContainerMenu menu = container.getMenu();
                ItemStack carried = menu.getCarried();
                Slot slot = slotAt(container, event.x(), event.y());
                if (slot == null) {
                    recordDebugEvent((left ? "left" : "right") + "-click: no slot under cursor; vanilla handled it");
                    return true;
                }
                int index = menu.slots.indexOf(slot);
                boolean clickedTrinketsSlot = isTrinketsSlot(slot);
                boolean clickedExpanded = !clickedTrinketsSlot || isExpandedTrinketsSlot(container, slot);
                AbstractContainerScreenAccessor clickPos = (AbstractContainerScreenAccessor) container;
                recordDebugEvent("slot click context: screen=" + container.getClass().getName()
                        + " menu=" + menu.getClass().getName()
                        + " index=" + index + " slotClass=" + slot.getClass().getName()
                        + " active=" + slot.isActive()
                        + " trinketsSlot=" + clickedTrinketsSlot
                        + " expanded=" + clickedExpanded
                        + " slotXY=" + (clickPos.universalutilitybelt$leftPos() + slot.x)
                        + "," + (clickPos.universalutilitybelt$topPos() + slot.y)
                        + " cursor=" + describe(carried)
                        + " target=" + describe(slot.getItem()));

                // Trinkets keeps collapsed base slots in the menu's slot list.
                // Do not treat a hidden worn slot as a clickable belt target.
                if (clickedTrinketsSlot && !clickedExpanded) {
                    recordDebugEvent("ignored click on collapsed Trinkets slot " + index);
                    return true;
                }

                if (carried.getItem() instanceof UtilityBeltItem) {
                    ItemStack target = slot.getItem();

                    if (target.isEmpty()) {
                        if (left) {
                            // Left-click an empty slot places the belt as a normal carried item.
                            recordDebugEvent("left-click empty menu slot " + index
                                    + ": vanilla places cursor belt into the slot");
                            return true;
                        }

                        BeltInventory carriedInventory = new BeltInventory(carried);
                        if (right && !carriedInventory.isEmpty()) {
                            // Let the native ItemStack overrideStackedOnOther hook perform
                            // bundle-style extraction as part of this menu click transaction.
                            // Do not send a second transfer packet or let vanilla swap the cursor.
                            recordDebugEvent("right-click empty menu slot " + index
                                    + ": passed to native belt extraction hook");
                            return true;
                        }
                        if (right && carriedInventory.isEmpty() && slot.mayPlace(carried)) {
                            // An empty belt has nothing to withdraw, so right-click places it.
                            recordDebugEvent("right-click empty menu slot " + index
                                    + ": empty cursor belt placed into the slot");
                            return true;
                        }

                        recordDebugEvent((left ? "left" : "right") + "-click empty menu slot " + index
                                + ": cursor belt stays held (slot cannot accept the belt or its contents)");
                        return false;
                    }

                    // On occupied slots, left-click deposits as much as fits and right-click
                    // deposits one item, leaving the belt on the cursor.
                    if ((left || right) && BeltDeposit.canDeposit(carried, target)) {
                        recordDebugEvent((left ? "left" : "right") + "-click menu slot " + index
                                + ": passed to native belt deposit hook for " + describe(target));
                        return true;
                    }

                    recordDebugEvent((left ? "left" : "right") + "-click menu slot " + index
                            + ": ignored; cursor belt stays held (item rejected or no capacity)");
                    return false;
                }

                // A tool on the cursor can also be deposited onto a belt in an inventory slot.
                // Left-click deposits as much as fits; right-click deposits exactly one.
                if ((left || right) && BeltDeposit.canDeposit(slot.getItem(), carried)) {
                    recordDebugEvent((left ? "left" : "right") + "-click belt in menu slot " + index
                            + ": deposit request sent for " + describe(carried) + " into belt");
                    ClientPlayNetworking.send(new DepositOntoBeltPayload(menu.containerId, index, left));
                    return false; // handled: do not run vanilla's pick-up/swap on the belt item
                }
                if ((left || right) && !carried.isEmpty() && slot.getItem().getItem() instanceof UtilityBeltItem) {
                    // A non-depositable cursor stack (for example, a vanilla bundle)
                    // must not fall through to vanilla's ordinary slot pickup/swap.
                    // Swapping the worn belt can make its container contents appear to
                    // vanish during client prediction and rollback.
                    recordDebugEvent((left ? "left" : "right") + "-click belt in menu slot " + index
                            + ": blocked; cursor item is not depositable or belt has no room");
                    return false;
                }
                return true;
            });

            ScreenEvents.afterExtract(screen).register((renderedScreen, graphics) -> {
                AbstractContainerMenu menu = container.getMenu();
                ItemStack carried = menu.getCarried();
                AbstractContainerScreenAccessor pos = (AbstractContainerScreenAccessor) container;
                StringBuilder renderState = new StringBuilder(container.getClass().getName())
                        .append(" cursor=").append(describe(carried));
                int slotIndex = 0;
                for (Slot slot : menu.slots) {
                    ItemStack target = slot.getItem();
                    boolean trinketsSlot = isTrinketsSlot(slot);
                    boolean candidate = !carried.isEmpty() && slot.isActive()
                            && BeltDeposit.canDeposit(target, carried);
                    boolean expanded = !trinketsSlot || isExpandedTrinketsSlot(container, slot);
                    boolean drawPlus = candidate && expanded;
                    int x = pos.universalutilitybelt$leftPos() + slot.x;
                    int y = pos.universalutilitybelt$topPos() + slot.y;

                    if (candidate || (trinketsSlot && target.getItem() instanceof UtilityBeltItem)) {
                        renderState.append(" | #").append(slotIndex)
                                .append(" ").append(slot.getClass().getName())
                                .append(" item=").append(describe(target))
                                .append(" active=").append(slot.isActive())
                                .append(" trinkets=").append(trinketsSlot)
                                .append(" expanded=").append(expanded)
                                .append(" plusCandidate=").append(candidate)
                                .append(" draw=").append(drawPlus)
                                .append(" xy=").append(x).append(",").append(y);
                    }

                    if (drawPlus) {
                        // The indicator is only drawn for a Trinkets slot when its
                        // actual expanded group/type widget is visible. Normal inventory
                        // belt slots retain their existing bundle-like indicator.
                        graphics.text(client.font, Component.literal("+"), x + 10, y - 1, 0xDDFFE066, true);
                    }
                    slotIndex++;
                }

                String signature = renderState.toString();
                if (!signature.equals(lastOverlaySignature)) {
                    lastOverlaySignature = signature;
                    recordDebugEvent("plus-render state changed: " + signature);
                }
            });
        });
    }

    /**
     * Snapshot the parent container's slot/render state for the developer screen.
     * The parent remains available while the debug screen is open.
     */
    public static List<String> debugRenderSnapshot(Screen parent) {
        if (!(parent instanceof AbstractContainerScreen<?> container)) {
            return List.of("Parent is not a container screen: "
                    + (parent == null ? "null" : parent.getClass().getName()),
                    "Open the player inventory (E), then press F8 and choose T.");
        }

        AbstractContainerMenu menu = container.getMenu();
        ItemStack carried = menu.getCarried();
        AbstractContainerScreenAccessor pos = (AbstractContainerScreenAccessor) container;
        List<String> result = new java.util.ArrayList<>();
        result.add("Screen: " + container.getClass().getName());
        result.add("Menu: " + menu.getClass().getName() + " id=" + menu.containerId);
        result.add("Cursor: " + describe(carried));
        result.add("Legend: expanded=true means a visible Trinkets group/type popup owns this slot.");
        int index = 0;
        for (Slot slot : menu.slots) {
            ItemStack target = slot.getItem();
            boolean trinketsSlot = isTrinketsSlot(slot);
            boolean candidate = !carried.isEmpty() && slot.isActive()
                    && BeltDeposit.canDeposit(target, carried);
            boolean expanded = !trinketsSlot || isExpandedTrinketsSlot(container, slot);
            boolean drawPlus = candidate && expanded;
            int x = pos.universalutilitybelt$leftPos() + slot.x;
            int y = pos.universalutilitybelt$topPos() + slot.y;
            if (trinketsSlot || target.getItem() instanceof UtilityBeltItem || candidate) {
                result.add("#" + index + " " + slot.getClass().getName()
                        + " | " + describe(target)
                        + " | active=" + slot.isActive()
                        + " | trinketsSlot=" + trinketsSlot
                        + " | expanded=" + expanded
                        + " | plusCandidate=" + candidate
                        + " | DRAW_PLUS=" + drawPlus
                        + " | xy=" + x + "," + y);
            }
            index++;
        }
        if (result.size() == 4) result.add("No Trinkets slots, belt slots, or plus candidates found in this menu.");
        return result;
    }

    private static boolean isTrinketsSlot(Slot slot) {
        return hasTypeName(slot.getClass(), "TrinketSlot");
    }

    /**
     * Trinkets versions differ in whether TrinketSlot is exposed as a concrete
     * superclass or an interface. Check the entire class/interface hierarchy;
     * checking interfaces only misclassified the concrete worn slot as an
     * ordinary inventory slot and drew the yellow plus while its popup was closed.
     */
    private static boolean hasTypeName(Class<?> type, String simpleName) {
        if (type == null) return false;

        // Avoid Class.getSimpleName(): transformed Minecraft inner classes can
        // have mismatched InnerClasses metadata after Mixin instrumentation,
        // which makes getSimpleName() throw IncompatibleClassChangeError.
        // Class.getName() reads the binary name without consulting that metadata.
        String binaryName = type.getName();    private static boolean hasTypeName(Class<?> type, String simpleName) {
        if (type == null) return false;
        String binaryName = type.getName();
        int separator = Math.max(binaryName.lastIndexOf('.'), binaryName.lastIndexOf('$'));
        String binarySimpleName = binaryName.substring(separator + 1);
        if (binarySimpleName.equals(simpleName)) return true;
        for (Class<?> iface : type.getInterfaces()) {
            if (hasTypeName(iface, simpleName)) return true;
        }
        return hasTypeName(type.getSuperclass(), simpleName);
    }

    /**
     * Trinkets keeps its underlying menu slots active even when the corresponding
     * popup is collapsed. The visible GroupHoverSlotWidget / TypeHoverSlotWidget
     * is the authoritative UI state: it must be visible and either own this slot
     * as a child or have it as its hidden base slot.
     */
    private static boolean isExpandedTrinketsSlot(AbstractContainerScreen<?> screen, Slot target) {
        try {
            Object children = screen.getClass().getMethod("children").invoke(screen);
            if (!(children instanceof Iterable<?> iterable)) return false;
            for (Object widget : iterable) {
                if (isExpandedWidgetForSlot(widget, target)) return true;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return false;
        }
        return false;
    }

    private static boolean isExpandedWidgetForSlot(Object widget, Slot target) {
        if (widget == null) return false;
        String name = widget.getClass().getName();
        if (name.contains("GroupHoverSlotWidget") || name.contains("TypeHoverSlotWidget")) {
            try {
                Object visible = widget.getClass().getMethod("isVisible").invoke(widget);
                if (Boolean.TRUE.equals(visible)) {
                    try {
                        var field = widget.getClass().getField("hiddenBehind");
                        Object hidden = field.get(widget);
                        if (hidden != null && slotOf(hidden) == target) return true;
                    } catch (ReflectiveOperationException ignored) {}
                    Object nested = widget.getClass().getMethod("children").invoke(widget);
                    if (nested instanceof Iterable<?> slots) {
                        for (Object child : slots) if (slotOf(child) == target) return true;
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                // Optional Trinkets UI is absent or this widget does not expose the expected API.
            }
        }
        return false;
    }

    private static Object slotOf(Object widget) {
        if (widget == null) return null;
        try {
            return widget.getClass().getMethod("slot").invoke(widget);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return null;
        }
    }

    private static Slot slotAt(AbstractContainerScreen<?> screen, double mouseX, double mouseY) {
        AbstractContainerScreenAccessor pos = (AbstractContainerScreenAccessor) screen;
        for (Slot slot : screen.getMenu().slots) {
            if (!slot.isActive()) continue;
            int x = pos.universalutilitybelt$leftPos() + slot.x;
            int y = pos.universalutilitybelt$topPos() + slot.y;
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) return slot;
        }
        return null;
    }
}
));
        String binarySimpleName = binaryName.substring(separator + 1);
        if (binarySimpleName.equals(simpleName)) return true;

        for (Class<?> iface : type.getInterfaces()) {
            if (hasTypeName(iface, simpleName)) return true;
        }
        return hasTypeName(type.getSuperclass(), simpleName);
    }

    /**
     * Trinkets keeps its underlying menu slots active even when the corresponding
     * popup is collapsed. The visible GroupHoverSlotWidget / TypeHoverSlotWidget
     * is the authoritative UI state: it must be visible and either own this slot
     * as a child or have it as its hidden base slot.
     */
    private static boolean isExpandedTrinketsSlot(AbstractContainerScreen<?> screen, Slot target) {
        try {
            Object children = screen.getClass().getMethod("children").invoke(screen);
            if (!(children instanceof Iterable<?> iterable)) return false;
            for (Object widget : iterable) {
                if (isExpandedWidgetForSlot(widget, target)) return true;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return false;
        }
        return false;
    }

    private static boolean isExpandedWidgetForSlot(Object widget, Slot target) {
        if (widget == null) return false;
        String name = widget.getClass().getName();
        if (name.contains("GroupHoverSlotWidget") || name.contains("TypeHoverSlotWidget")) {
            try {
                Object visible = widget.getClass().getMethod("isVisible").invoke(widget);
                if (Boolean.TRUE.equals(visible)) {
                    try {
                        var field = widget.getClass().getField("hiddenBehind");
                        Object hidden = field.get(widget);
                        if (hidden != null && slotOf(hidden) == target) return true;
                    } catch (ReflectiveOperationException ignored) {}
                    Object nested = widget.getClass().getMethod("children").invoke(widget);
                    if (nested instanceof Iterable<?> slots) {
                        for (Object child : slots) if (slotOf(child) == target) return true;
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                // Optional Trinkets UI is absent or this widget does not expose the expected API.
            }
        }
        return false;
    }

    private static Object slotOf(Object widget) {
        if (widget == null) return null;
        try {
            return widget.getClass().getMethod("slot").invoke(widget);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return null;
        }
    }

    private static Slot slotAt(AbstractContainerScreen<?> screen, double mouseX, double mouseY) {
        AbstractContainerScreenAccessor pos = (AbstractContainerScreenAccessor) screen;
        for (Slot slot : screen.getMenu().slots) {
            if (!slot.isActive()) continue;
            int x = pos.universalutilitybelt$leftPos() + slot.x;
            int y = pos.universalutilitybelt$topPos() + slot.y;
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) return slot;
        }
        return null;
    }
}
));
        String binarySimpleName = binaryName.substring(separator + 1);
        if (binarySimpleName.equals(simpleName)) return true;

        for (Class<?> iface : type.getInterfaces()) {
            if (hasTypeName(iface, simpleName)) return true;
        }
        return hasTypeName(type.getSuperclass(), simpleName);
    }

    /**
     * Trinkets keeps its underlying menu slots active even when the corresponding
     * popup is collapsed. The visible GroupHoverSlotWidget / TypeHoverSlotWidget
     * is the authoritative UI state: it must be visible and either own this slot
     * as a child or have it as its hidden base slot.
     */
    private static boolean isExpandedTrinketsSlot(AbstractContainerScreen<?> screen, Slot target) {
        try {
            Object children = screen.getClass().getMethod("children").invoke(screen);
            if (!(children instanceof Iterable<?> iterable)) return false;
            for (Object widget : iterable) {
                if (isExpandedWidgetForSlot(widget, target)) return true;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return false;
        }
        return false;
    }

    private static boolean isExpandedWidgetForSlot(Object widget, Slot target) {
        if (widget == null) return false;
        String name = widget.getClass().getName();
        if (name.contains("GroupHoverSlotWidget") || name.contains("TypeHoverSlotWidget")) {
            try {
                Object visible = widget.getClass().getMethod("isVisible").invoke(widget);
                if (Boolean.TRUE.equals(visible)) {
                    try {
                        var field = widget.getClass().getField("hiddenBehind");
                        Object hidden = field.get(widget);
                        if (hidden != null && slotOf(hidden) == target) return true;
                    } catch (ReflectiveOperationException ignored) {}
                    Object nested = widget.getClass().getMethod("children").invoke(widget);
                    if (nested instanceof Iterable<?> slots) {
                        for (Object child : slots) if (slotOf(child) == target) return true;
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                // Optional Trinkets UI is absent or this widget does not expose the expected API.
            }
        }
        return false;
    }

    private static Object slotOf(Object widget) {
        if (widget == null) return null;
        try {
            return widget.getClass().getMethod("slot").invoke(widget);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return null;
        }
    }

    private static Slot slotAt(AbstractContainerScreen<?> screen, double mouseX, double mouseY) {
        AbstractContainerScreenAccessor pos = (AbstractContainerScreenAccessor) screen;
        for (Slot slot : screen.getMenu().slots) {
            if (!slot.isActive()) continue;
            int x = pos.universalutilitybelt$leftPos() + slot.x;
            int y = pos.universalutilitybelt$topPos() + slot.y;
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) return slot;
        }
        return null;
    }
}
));
        String binarySimpleName = binaryName.substring(separator + 1);
        if (binarySimpleName.equals(simpleName)) return true;

        for (Class<?> iface : type.getInterfaces()) {
            if (hasTypeName(iface, simpleName)) return true;
        }
        return hasTypeName(type.getSuperclass(), simpleName);
    }

    /**
     * Trinkets keeps its underlying menu slots active even when the corresponding
     * popup is collapsed. The visible GroupHoverSlotWidget / TypeHoverSlotWidget
     * is the authoritative UI state: it must be visible and either own this slot
     * as a child or have it as its hidden base slot.
     */
    private static boolean isExpandedTrinketsSlot(AbstractContainerScreen<?> screen, Slot target) {
        try {
            Object children = screen.getClass().getMethod("children").invoke(screen);
            if (!(children instanceof Iterable<?> iterable)) return false;
            for (Object widget : iterable) {
                if (isExpandedWidgetForSlot(widget, target)) return true;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return false;
        }
        return false;
    }

    private static boolean isExpandedWidgetForSlot(Object widget, Slot target) {
        if (widget == null) return false;
        String name = widget.getClass().getName();
        if (name.contains("GroupHoverSlotWidget") || name.contains("TypeHoverSlotWidget")) {
            try {
                Object visible = widget.getClass().getMethod("isVisible").invoke(widget);
                if (Boolean.TRUE.equals(visible)) {
                    try {
                        var field = widget.getClass().getField("hiddenBehind");
                        Object hidden = field.get(widget);
                        if (hidden != null && slotOf(hidden) == target) return true;
                    } catch (ReflectiveOperationException ignored) {}
                    Object nested = widget.getClass().getMethod("children").invoke(widget);
                    if (nested instanceof Iterable<?> slots) {
                        for (Object child : slots) if (slotOf(child) == target) return true;
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                // Optional Trinkets UI is absent or this widget does not expose the expected API.
            }
        }
        return false;
    }

    private static Object slotOf(Object widget) {
        if (widget == null) return null;
        try {
            return widget.getClass().getMethod("slot").invoke(widget);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return null;
        }
    }

    private static Slot slotAt(AbstractContainerScreen<?> screen, double mouseX, double mouseY) {
        AbstractContainerScreenAccessor pos = (AbstractContainerScreenAccessor) screen;
        for (Slot slot : screen.getMenu().slots) {
            if (!slot.isActive()) continue;
            int x = pos.universalutilitybelt$leftPos() + slot.x;
            int y = pos.universalutilitybelt$topPos() + slot.y;
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) return slot;
        }
        return null;
    }
}