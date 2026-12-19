package com.universalutilitybelt.client;

import com.universalutilitybelt.inventory.BeltDeposit;
import com.universalutilitybelt.inventory.BeltWithdraw;
import com.universalutilitybelt.client.screen.BeltDebugScreen;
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
import java.util.ArrayList;
import java.util.List;

/**
 * Click a tool onto a belt item, wherever the belt sits (inventory, chest, equipped slot):
 * left-clicking a belt with a depositable item on the cursor stores it in the belt, and a small
 * "+" appears in the belt's top-right corner while that is possible.
 * Creative's inventory is skipped because its slots are client-side only.
 */
public final class BeltItemDepositClient {
    private BeltItemDepositClient() {}

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof AbstractContainerScreen<?> container) || screen instanceof CreativeModeInventoryScreen) return;

            ScreenMouseEvents.allowMouseClick(screen).register((clickedScreen, event) -> {
                boolean left = event.isLeftMouse();
                boolean right = event.button() == 1;
                if (!left && !right) return true;
                AbstractContainerMenu menu = container.getMenu();
                ItemStack carried = menu.getCarried();
                Slot slot = slotAt(container, event.x(), event.y());
                if (slot == null) return true;
                int index = menu.slots.indexOf(slot);
                BeltDebugScreen.record("CLICK screen=" + container.getClass().getName()
                        + " slot=" + index + " slotClass=" + slot.getClass().getName()
                        + " active=" + slot.isActive()
                        + " cursor=" + itemName(carried)
                        + " target=" + itemName(slot.getItem())
                        + " button=" + (left ? "LEFT" : "RIGHT"));

                if (carried.getItem() instanceof UtilityBeltItem) {
                    // Belt on the cursor, like a bundle: left-click an item to store it in the belt,
                    // right-click an empty slot to take the belt's next tool out for good.
                    if (left && BeltDeposit.canDeposit(carried, slot.getItem())) {
                        BeltDebugScreen.record("ACTION store-from-slot requested container=" + menu.containerId + " slot=" + index);
                        ClientPlayNetworking.send(new StoreFromSlotPayload(menu.containerId, index));
                        return false;
                    }
                    if (right && BeltWithdraw.canWithdrawInto(carried, slot)) {
                        BeltDebugScreen.record("ACTION withdraw-from-belt requested container=" + menu.containerId + " slot=" + index);
                        ClientPlayNetworking.send(new WithdrawFromBeltPayload(menu.containerId, index));
                        return false;
                    }
                    return true;
                }

                // Tool on the cursor, belt in the slot: left-click stores it.
                if (left && BeltDeposit.canDeposit(slot.getItem(), carried)) {
                    BeltDebugScreen.record("ACTION deposit-onto-belt requested container=" + menu.containerId + " slot=" + index);
                    ClientPlayNetworking.send(new DepositOntoBeltPayload(menu.containerId, index));
                    return false; // handled: do not run vanilla's pick-up/swap on the belt item
                }
                return true;
            });

            ScreenEvents.afterExtract(screen).register((renderedScreen, graphics) -> {
                AbstractContainerMenu menu = container.getMenu();
                ItemStack carried = menu.getCarried();
                AbstractContainerScreenAccessor pos = (AbstractContainerScreenAccessor) container;
                List<String> snapshot = new ArrayList<>();
                List<String> prioritySnapshot = new ArrayList<>();
                int slotIndex = 0;
                int plusCandidates = 0;
                for (Slot slot : menu.slots) {
                    ItemStack target = slot.getItem();
                    boolean depositCandidate = !carried.isEmpty() && slot.isActive()
                            && BeltDeposit.canDeposit(target, carried);
                    int x = pos.universalutilitybelt$leftPos() + slot.x;
                    int y = pos.universalutilitybelt$topPos() + slot.y;
                    String description = "#" + slotIndex + " " + slot.getClass().getSimpleName()
                            + " active=" + slot.isActive()
                            + " xy=" + x + "," + y
                            + " item=" + itemName(target)
                            + " belt=" + (target.getItem() instanceof UtilityBeltItem)
                            + " plusCandidate=" + depositCandidate;
                    snapshot.add(description);
                    if (depositCandidate || target.getItem() instanceof UtilityBeltItem) prioritySnapshot.add(description);
                    if (depositCandidate) {
                        plusCandidates++;
                        BeltDebugScreen.recordOverlay("DRAW + screen=" + container.getClass().getName()
                                + " slot=" + slotIndex + " slotClass=" + slot.getClass().getName()
                                + " coords=" + x + "," + y
                                + " target=" + itemName(target)
                                + " cursor=" + itemName(carried)
                                + " active=" + slot.isActive());
                        // Existing behavior retained while the tracker identifies the
                        // exact Trinkets slot and expanded-state signal at runtime.
                        graphics.text(client.font, Component.literal("+"), x + 10, y - 1, 0xDDFFE066, true);
                    }
                    slotIndex++;
                }
                prioritySnapshot.addAll(snapshot);
                BeltDebugScreen.setContainerSnapshot(container.getClass().getName()
                        + " | menu=" + menu.getClass().getName()
                        + " | cursor=" + itemName(carried)
                        + " | plusCandidates=" + plusCandidates, prioritySnapshot);
            });
        });
    }

    private static String itemName(ItemStack stack) {
        return stack.isEmpty() ? "EMPTY" : stack.getHoverName().getString();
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
