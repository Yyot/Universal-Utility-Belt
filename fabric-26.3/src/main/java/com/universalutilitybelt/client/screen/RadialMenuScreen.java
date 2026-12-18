package com.universalutilitybelt.client.screen;

import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.client.UniversalUtilityBeltClient;
import com.universalutilitybelt.network.ToggleActiveBeltSlotPayload;
import com.universalutilitybelt.network.DepositToBeltSlotPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;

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

    @Override public boolean keyReleased(KeyEvent event) {
        // Match the actual configured binding rather than comparing a raw SDL
        // event code to the legacy key constant. This also respects user rebinding.
        if (UniversalUtilityBeltClient.RADIAL_MENU != null
                && UniversalUtilityBeltClient.RADIAL_MENU.matches(event)) {
            Minecraft.getInstance().gui.setScreen(null);
            return true;
        }
        return super.keyReleased(event);
    }

    private int centerX() { return this.width / 2; }
    private int centerY() { return this.height / 2; }
    private int xFor(int slot) { return slot == 8 ? centerX() - BOX / 2 : centerX() + (int)(Math.cos(-Math.PI / 2 + slot * Math.PI / 4) * RADIUS) - BOX / 2; }
    private int yFor(int slot) { return slot == 8 ? centerY() - BOX / 2 : centerY() + (int)(Math.sin(-Math.PI / 2 + slot * Math.PI / 4) * RADIUS) - BOX / 2; }

    private static final Identifier WHEEL = texture("radial_wheel");
    private static final Identifier POUCH = texture("radial_pouch");
    private static final Identifier POUCH_HOVER = texture("radial_pouch_hover");
    private static final Identifier BUCKLE = texture("radial_buckle");
    private static final Identifier BUCKLE_HOVER = texture("radial_buckle_hover");
    private static final int WHEEL_SIZE = 220;
    private double pointerX = -1;
    private double pointerY = -1;

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "textures/gui/" + name + ".png");
    }

    private static void draw(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int size) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, size, size, size, size, size, size);
    }

    /** Dark leather tag behind text so it stays readable over any world. */
    private static void tag(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
        graphics.fill(left, top, right, bottom, 0xB0301810);
        graphics.fill(left, top, right, top + 1, 0xFFB87232);
        graphics.fill(left, bottom - 1, right, bottom, 0xFFB87232);
    }

    @Override public void mouseMoved(double mouseX, double mouseY) {
        pointerX = mouseX;
        pointerY = mouseY;
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        Minecraft client = Minecraft.getInstance();
        ItemStack carried = client.player == null ? ItemStack.EMPTY
                : client.player.getInventory().getItem(client.player.getInventory().getSelectedSlot());

        draw(graphics, WHEEL, centerX() - WHEEL_SIZE / 2, centerY() - WHEEL_SIZE / 2, WHEEL_SIZE);
        for (int i = 0; i < 9; i++) {
            int x = xFor(i), y = yFor(i);
            boolean hovered = pointerX >= x && pointerX < x + BOX && pointerY >= y && pointerY < y + BOX;
            Identifier frame = i == 8 ? (hovered ? BUCKLE_HOVER : BUCKLE) : (hovered ? POUCH_HOVER : POUCH);
            draw(graphics, frame, x, y, BOX);
            // Always render the belt snapshot: remaining items must stay visible after a one-item withdrawal.
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty()) {
                graphics.item(stack, x + 11, y + 13);
                graphics.itemDecorations(this.font, stack, x + 11, y + 13);
            }
            // Slot numbers match the belt screen, left to right: 1 to 9.
            graphics.fill(x + 2, y + 2, x + 11, y + 12, 0xB0201008);
            graphics.text(this.font, Component.literal(String.valueOf(i + 1)), x + 4, y + 3, 0xFFFFFFFF, true);
        }

        // Keep the screen's translatable title for accessibility; render the branded radial header separately.
        Component header = Component.literal("✦  UTILITY BELT  ✦").withStyle(ChatFormatting.GOLD);
        int titleWidth = this.font.width(header);
        int titleY = centerY() - RADIUS - 42;
        tag(graphics, centerX() - titleWidth / 2 - 8, titleY - 4, centerX() + titleWidth / 2 + 8, titleY + 12);
        graphics.text(this.font, header, centerX() - titleWidth / 2, titleY, 0xFFFFFFFF, true);

        Component hint = carried.isEmpty()
                ? Component.translatable("screen.universalutilitybelt.radial_hint")
                : Component.literal("Click an empty slot to return your tool");
        // The held item sits beside the hint, where the center pouch cannot cover it.
        int iconSpace = carried.isEmpty() ? 0 : 20;
        int width = this.font.width(hint) + iconSpace;
        int left = centerX() - width / 2;
        int hintY = centerY() + RADIUS + 30;
        tag(graphics, left - 6, hintY - 6, left + width + 6, hintY + 14);
        if (!carried.isEmpty()) {
            graphics.item(carried, left, hintY - 4);
            graphics.itemDecorations(this.font, carried, left, hintY - 4);
        }
        graphics.text(this.font, hint, left + iconSpace, hintY, 0xFFFFFFFF, true);
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        for (int i = 0; i < 9; i++) {
            int x = xFor(i), y = yFor(i);
            if (mx >= x && mx < x + BOX && my >= y && my < y + BOX) {
                ItemStack carried = Minecraft.getInstance().player == null ? ItemStack.EMPTY
                        : Minecraft.getInstance().player.getInventory().getItem(Minecraft.getInstance().player.getInventory().getSelectedSlot());
                if (inventory.getItem(i).isEmpty() && !carried.isEmpty()
                        && !(carried.getItem() instanceof com.universalutilitybelt.item.UtilityBeltItem)) {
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
