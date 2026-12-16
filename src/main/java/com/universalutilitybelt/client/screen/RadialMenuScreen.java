package com.universalutilitybelt.client.screen;

import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.network.ToggleActiveBeltSlotPayload;
import com.universalutilitybelt.network.DepositToBeltSlotPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.client.Minecraft;

/** Nine-position radial utility selector. Clicking a segment swaps it into the main hand server-side. */
public class RadialMenuScreen extends Screen {
    private final BeltInventory inventory;
    private static final int RADIUS = 82;
    private static final int BOX = 38;
    private static int activeSlot = -1;
    private static int activeHotbarSlot = -1;
    private static ItemStack activeStack = ItemStack.EMPTY;
    private static final String BORROWED_TRACKING_KEY = "universalutilitybelt_borrowed_id";

    private static boolean isTrackedBorrowed(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && !data.copyTag().getString(BORROWED_TRACKING_KEY).orElse("").isEmpty();
    }
    private static final String BORROWED_TRACKING_KEY = "universalutilitybelt_borrowed_id";


    public RadialMenuScreen(BeltInventory inventory) {
        super(Component.translatable("screen.universalutilitybelt.radial"));
        this.inventory = inventory;
        Minecraft client = Minecraft.getInstance();
        if (activeSlot >= 0 && client.player != null && client.player.getInventory().getSelectedSlot() != activeHotbarSlot) {
            activeSlot = -1;
            activeHotbarSlot = -1;
            activeStack = ItemStack.EMPTY;
        }
    }
    @Override public boolean isPauseScreen() { return false; }

    private int centerX() { return this.width / 2; }
    private int centerY() { return this.height / 2; }
    private int xFor(int slot) { return slot == 8 ? centerX() - BOX / 2 : centerX() + (int)(Math.cos(-Math.PI / 2 + slot * Math.PI / 4) * RADIUS) - BOX / 2; }
    private int yFor(int slot) { return slot == 8 ? centerY() - BOX / 2 : centerY() + (int)(Math.sin(-Math.PI / 2 + slot * Math.PI / 4) * RADIUS) - BOX / 2; }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.fill(centerX() - 3, centerY() - 3, centerX() + 3, centerY() + 3, 0xFFB68B45);
        Minecraft client = Minecraft.getInstance();
        ItemStack carried = client.player == null ? ItemStack.EMPTY
                : client.player.getInventory().getItem(client.player.getInventory().getSelectedSlot());
        if (!carried.isEmpty()) {
            graphics.item(carried, centerX() - 8, centerY() - 8);
            graphics.itemDecorations(this.font, carried, centerX() - 8, centerY() - 8);
        }
        graphics.text(this.font, this.title, centerX() - this.font.width(this.title) / 2, centerY() - RADIUS - 42, 0xFFFFFFFF, true);
        for (int i = 0; i < 9; i++) {
            int x = xFor(i), y = yFor(i);
            graphics.fill(x, y, x + BOX, y + BOX, 0xDD202020);
            graphics.fill(x, y, x + BOX, y + 1, 0xFFE0B96A);
            // Always render the belt snapshot: remaining items must stay visible after a one-item withdrawal.
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty()) {
                graphics.item(stack, x + 11, y + 11);
                graphics.itemDecorations(this.font, stack, x + 11, y + 11);
            } else {
                graphics.fill(x + 17, y + 17, x + 21, y + 21, 0xFF777777);
            }
        }
        Component hint = carried.isEmpty()
                ? Component.translatable("screen.universalutilitybelt.radial_hint")
                : isTrackedBorrowed(carried)
                    ? Component.literal("Click an empty slot to return this borrowed item")
                    : Component.translatable("screen.universalutilitybelt.radial_hint");
        graphics.text(this.font, hint, centerX() - this.font.width(hint) / 2, centerY() + RADIUS + 28, 0xFFCCCCCC, false);
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        for (int i = 0; i < 9; i++) {
            int x = xFor(i), y = yFor(i);
            if (mx >= x && mx < x + BOX && my >= y && my < y + BOX) {
                ItemStack carried = Minecraft.getInstance().player == null ? ItemStack.EMPTY
                        : Minecraft.getInstance().player.getInventory().getItem(Minecraft.getInstance().player.getInventory().getSelectedSlot());
                if (inventory.getItem(i).isEmpty() && isTrackedBorrowed(carried)
                        && inventory.canPlaceItem(i, carried)) {
                    ClientPlayNetworking.send(new DepositToBeltSlotPayload(i));
                    this.onClose();
                    return true;
                }
                if (i == activeSlot) {
                    ClientPlayNetworking.send(new ToggleActiveBeltSlotPayload(i, event.hasShiftDown()));
                    activeSlot = -1;
                    activeHotbarSlot = -1;
                    activeStack = ItemStack.EMPTY;
                } else if (!inventory.getItem(i).isEmpty()) {
                    ClientPlayNetworking.send(new ToggleActiveBeltSlotPayload(i, event.hasShiftDown()));
                    ItemStack chosen = inventory.getItem(i);
                    // The selected item is now cached as the live held stack on the
                    // server, so keep its radial slot visually empty for every item.
                    // Switching hotbar slots returns the used stack (including updated
                    // bucket contents/durability) to this exact belt slot.
                    activeSlot = i;
                    activeStack = ItemStack.EMPTY;
                    Minecraft client = Minecraft.getInstance();
                    activeHotbarSlot = client.player == null ? -1 : client.player.getInventory().getSelectedSlot();
                }
                this.onClose();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
