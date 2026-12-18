package com.universalutilitybelt.client;

import com.universalutilitybelt.inventory.BeltDeposit;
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

                if (carried.getItem() instanceof UtilityBeltItem) {
                    // Belt on the cursor, like a bundle: left-click an item to store it in the belt,
                    // right-click an empty slot to take the belt's next tool out for good.
                    if (left && BeltDeposit.canDeposit(carried, slot.getItem())) {
                        ClientPlayNetworking.send(new StoreFromSlotPayload(menu.containerId, index));
                        return false;
                    }
                    if (right && BeltWithdraw.canWithdrawInto(carried, slot)) {
                        ClientPlayNetworking.send(new WithdrawFromBeltPayload(menu.containerId, index));
                        return false;
                    }
                    return true;
                }

                // Tool on the cursor, belt in the slot: left-click stores it.
                if (left && BeltDeposit.canDeposit(slot.getItem(), carried)) {
                    ClientPlayNetworking.send(new DepositOntoBeltPayload(menu.containerId, index));
                    return false; // handled: do not run vanilla's pick-up/swap on the belt item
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
