package com.universalutilitybelt.client;

import com.universalutilitybelt.inventory.BeltDeposit;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.inventory.BeltWithdraw;
import com.universalutilitybelt.client.BeltDebugLog;
import com.universalutilitybelt.item.UtilityBeltItem;
import com.universalutilitybelt.mixin.AbstractContainerScreenAccessor;
import com.universalutilitybelt.network.DepositOntoBeltPayload;
import com.universalutilitybelt.network.StoreFromSlotPayload;
import com.universalutilitybelt.network.WithdrawFromBeltPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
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
    private static final int DEBUG_EVENT_LIMIT = 8;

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

                if (carried.getItem() instanceof UtilityBeltItem) {
                    ItemStack target = slot.getItem();

                    if (target.isEmpty()) {
                        if (left) {
                            // Left-click an empty slot places the belt as a normal carried item.
                            recordDebugEvent("left-click empty menu slot " + index
                                    + ": vanilla places cursor belt into the slot");
                            return true;
                        }

                        if (right && BeltWithdraw.canWithdrawInto(carried, slot)) {
                            // With contents, right-click pulls one pouch stack into the slot and
                            // keeps the belt on the cursor.
                            recordDebugEvent("right-click empty menu slot " + index
                                    + ": cursor belt withdrawal request sent");
                            ClientPlayNetworking.send(new WithdrawFromBeltPayload(menu.containerId, index));
                            return false;
                        }

                        BeltInventory carriedInventory = new BeltInventory(carried);
                        if (right && BeltWithdraw.nextSlot(carriedInventory) < 0 && slot.mayPlace(carried)) {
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
                                + ": cursor belt deposit request sent for " + describe(target));
                        ClientPlayNetworking.send(new StoreFromSlotPayload(menu.containerId, index, left));
                        return false;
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
                    recordDebugEvent((left ? "left" : "right") + "-click belt in menu slot " + index
                            + ": not intercepted; cursor item rejected or belt has no room");
                }
                return true;
            });

            ScreenEvents.afterExtract(screen).register((renderedScreen, graphics) -> {
                AbstractContainerMenu menu = container.getMenu();
                ItemStack carried = menu.getCarried();
                if (carried.isEmpty()) return;
                AbstractContainerScreenAccessor pos = (AbstractContainerScreenAccessor) container;
                for (Slot slot : menu.slots) {
                    if (!slot.isActive() || !BeltDeposit.canDeposit(slot.getItem(), carried)) continue;
                    int x = pos.universalutilitybelt$leftPos() + slot.x;
                    int y = pos.universalutilitybelt$topPos() + slot.y;
                    // Small, slightly translucent, tucked into the item's top-right corner.
                    graphics.text(client.font, Component.literal("+"), x + 10, y - 1, 0xDDFFE066, true);
                }
            });
        });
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
