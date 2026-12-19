package com.universalutilitybelt.client;

import com.universalutilitybelt.inventory.BeltDeposit;
import com.universalutilitybelt.client.BeltDebugLog;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.inventory.BeltWithdraw;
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
 * Creative's inventory is skipped because its slots are client-side only.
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
        BeltDebugLog.Level level;
        if (lower.contains("stored ") || lower.contains("deposited ") || lower.contains("withdraw request sent")) {
            level = BeltDebugLog.Level.SUCCESS;
        } else if (lower.contains("not intercepted") || lower.contains("reject") || lower.contains("no room")) {
            level = BeltDebugLog.Level.ERROR;
        } else if (lower.contains("no slot under cursor") || lower.contains("no belt withdrawal applies")) {
            level = BeltDebugLog.Level.WARNING;
        } else {
            level = BeltDebugLog.Level.INFO;
        }
        BeltDebugLog.add(level, "Belt", message);
    }

    private static String describe(ItemStack stack) {
        return stack.isEmpty() ? "empty" : stack.getHoverName().getString() + " x" + stack.getCount();
    }

    private static String withdrawalReason(ItemStack carriedBelt, Slot target) {
        if (carriedBelt.isEmpty() || !(carriedBelt.getItem() instanceof UtilityBeltItem))
            return "not intercepted: cursor does not hold a belt";
        if (carriedBelt.getCount() != 1) return "not intercepted: belt stack count must be 1";
        if (!target.isActive()) return "not intercepted: target slot is inactive";
        if (target.hasItem()) return "not intercepted: target slot is occupied; right-click an empty slot";
        BeltInventory belt = new BeltInventory(carriedBelt);
        int sourceSlot = BeltWithdraw.nextSlot(belt);
        if (sourceSlot < 0) return "not intercepted: belt is empty";
        ItemStack next = belt.getItem(sourceSlot);
        if (!target.mayPlace(next)) return "not intercepted: target slot rejects " + describe(next);
        return "withdraw request sent from belt slot " + (sourceSlot + 1);
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof AbstractContainerScreen<?> container) || screen instanceof CreativeModeInventoryScreen) return;

            ScreenMouseEvents.allowMouseClick(screen).register((clickedScreen, event) -> {
                boolean left = event.isLeftMouse();
                boolean right = event.button() == 1;
                if (!left && !right) return true;
                String button = left ? "left-click" : "right-click";
                AbstractContainerMenu menu = container.getMenu();
                ItemStack carried = menu.getCarried();
                Slot slot = slotAt(container, event.x(), event.y());
                if (slot == null) {
                    recordDebugEvent(button + " menu " + menu.getClass().getSimpleName()
                            + ": no slot under cursor; vanilla handled it");
                    return true;
                }
                int index = menu.slots.indexOf(slot);
                ItemStack targetStack = slot.getItem();

                if (carried.getItem() instanceof UtilityBeltItem) {
                    if (left) {
                        if (BeltDeposit.canDeposit(carried, targetStack)) {
                            recordDebugEvent("left-click menu slot " + index + ": stored "
                                    + describe(targetStack) + " into cursor belt");
                            ClientPlayNetworking.send(new StoreFromSlotPayload(menu.containerId, index));
                            return false;
                        }
                        recordDebugEvent("left-click menu slot " + index + ": not intercepted; "
                                + "item is rejected or belt has no room");
                    } else {
                        String reason = withdrawalReason(carried, slot);
                        recordDebugEvent("right-click menu slot " + index + ": " + reason);
                        if (reason.startsWith("withdraw request sent")) {
                            ClientPlayNetworking.send(new WithdrawFromBeltPayload(menu.containerId, index));
                            return false;
                        }
                    }
                    return true;
                }

                if (left && BeltDeposit.canDeposit(targetStack, carried)) {
                    recordDebugEvent("left-click belt in menu slot " + index + ": deposited "
                            + describe(carried) + " into the belt");
                    ClientPlayNetworking.send(new DepositOntoBeltPayload(menu.containerId, index));
                    return false; // handled: do not run vanilla's pick-up/swap on the belt item
                }
                if (left && targetStack.getItem() instanceof UtilityBeltItem) {
                    recordDebugEvent("left-click belt in menu slot " + index
                            + ": not intercepted; cursor item is rejected or belt is full");
                } else if (right) {
                    recordDebugEvent("right-click menu slot " + index + " with cursor "
                            + describe(carried) + ": no belt withdrawal applies; vanilla handled it");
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
