package com.universalutilitybelt.client.screen;

import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.network.ToggleActiveBeltSlotPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.BucketItem;
import net.minecraft.client.Minecraft;

/** Nine-position radial utility selector. Clicking a segment swaps it into the main hand server-side. */
public class RadialMenuScreen extends Screen {
    private final BeltInventory inventory;
    private static final int RADIUS = 82;
    private static final int BOX = 38;
    private static int activeSlot = -1;
    private static int activeHotbarSlot = -1;
    private static ItemStack activeStack = ItemStack.EMPTY;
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
        graphics.text(this.font, this.title, centerX() - this.font.width(this.title) / 2, centerY() - RADIUS - 42, 0xFFFFFFFF, true);
        for (int i = 0; i < 9; i++) {
            int x = xFor(i), y = yFor(i);
            graphics.fill(x, y, x + BOX, y + BOX, 0xDD202020);
            graphics.fill(x, y, x + BOX, y + 1, 0xFFE0B96A);
            ItemStack stack = i == activeSlot ? activeStack : inventory.getItem(i);
            if (!stack.isEmpty()) {
                graphics.item(stack, x + 11, y + 11);
            } else {
                graphics.fill(x + 17, y + 17, x + 21, y + 21, 0xFF777777);
            }
        }
        Component hint = Component.translatable("screen.universalutilitybelt.radial_hint");
        graphics.text(this.font, hint, centerX() - this.font.width(hint) / 2, centerY() + RADIUS + 28, 0xFFCCCCCC, false);
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        for (int i = 0; i < 9; i++) {
            int x = xFor(i), y = yFor(i);
            if (mx >= x && mx < x + BOX && my >= y && my < y + BOX) {
                if (i == activeSlot) {
                    ClientPlayNetworking.send(new ToggleActiveBeltSlotPayload(i));
                    activeSlot = -1;
                    activeHotbarSlot = -1;
                    activeStack = ItemStack.EMPTY;
                } else if (!inventory.getItem(i).isEmpty()) {
                    ClientPlayNetworking.send(new ToggleActiveBeltSlotPayload(i));
                    ItemStack chosen = inventory.getItem(i);
                    if (chosen.getItem() instanceof BucketItem || chosen.is(Items.MILK_BUCKET)) {
                        // A bucket stays in the hand and is manually deposited with Ctrl+B.
                        // Never cache it as an active belt item: that would resurrect a stale radial icon.
                        activeSlot = -1;
                        activeHotbarSlot = -1;
                        activeStack = ItemStack.EMPTY;
                    } else {
                        activeSlot = i;
                        activeStack = chosen.copy();
                        Minecraft client = Minecraft.getInstance();
                        activeHotbarSlot = client.player == null ? -1 : client.player.getInventory().getSelectedSlot();
                    }
                }
                this.onClose();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
