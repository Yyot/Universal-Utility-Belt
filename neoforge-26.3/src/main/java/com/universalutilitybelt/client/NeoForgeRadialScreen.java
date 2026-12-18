package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeContent;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** NeoForge port of the existing nine-position radial selector. Its layout and artwork are preserved. */
public final class NeoForgeRadialScreen extends Screen {
    private final NeoForgeBeltInventory inventory;
    private static final int RADIUS = 82, BOX = 38, WHEEL_SIZE = 220;
    private static int activeSlot = -1, activeHotbarSlot = -1;
    private double pointerX = -1, pointerY = -1;

    private static final Identifier WHEEL = texture("radial_wheel");
    private static final Identifier POUCH = texture("radial_pouch");
    private static final Identifier POUCH_HOVER = texture("radial_pouch_hover");
    private static final Identifier BUCKLE = texture("radial_buckle");
    private static final Identifier BUCKLE_HOVER = texture("radial_buckle_hover");

    public NeoForgeRadialScreen(NeoForgeBeltInventory inventory) {
        super(Component.translatable("screen.universalutilitybelt.radial"));
        this.inventory = inventory;
        Minecraft client = Minecraft.getInstance();
        if (activeSlot >= 0 && client.player != null
                && client.player.getInventory().getSelectedSlot() != activeHotbarSlot) {
            activeSlot = -1;
            activeHotbarSlot = -1;
        }
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean keyReleased(KeyEvent event) {
        if (NeoForgeClientEvents.radialMenuMatches(event)) { Minecraft.getInstance().gui.setScreen(null); return true; }
        return super.keyReleased(event);
    }
    private int centerX() { return width / 2; }
    private int centerY() { return height / 2; }
    private int xFor(int slot) { return slot == 8 ? centerX() - BOX / 2 : centerX() + (int)(Math.cos(-Math.PI / 2 + slot * Math.PI / 4) * RADIUS) - BOX / 2; }
    private int yFor(int slot) { return slot == 8 ? centerY() - BOX / 2 : centerY() + (int)(Math.sin(-Math.PI / 2 + slot * Math.PI / 4) * RADIUS) - BOX / 2; }
    private static Identifier texture(String name) { return Identifier.fromNamespaceAndPath("universalutilitybelt", "textures/gui/" + name + ".png"); }
    private static void draw(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int size) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, size, size, size, size, size, size);
    }
    private static void tag(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
        graphics.fill(left, top, right, bottom, 0xB0301810);
        graphics.fill(left, top, right, top + 1, 0xFFB87232);
        graphics.fill(left, bottom - 1, right, bottom, 0xFFB87232);
    }
    @Override public void mouseMoved(double mouseX, double mouseY) { pointerX = mouseX; pointerY = mouseY; }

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
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty()) {
                graphics.item(stack, x + 11, y + 13);
                graphics.itemDecorations(font, stack, x + 11, y + 13);
            }
            graphics.fill(x + 2, y + 2, x + 11, y + 12, 0xB0201008);
            graphics.text(font, Component.literal(String.valueOf(i + 1)), x + 4, y + 3, 0xFFFFFFFF, true);
        }
        Component header = Component.literal("✦  UTILITY BELT  ✦").withStyle(ChatFormatting.GOLD);
        int titleWidth = font.width(header), titleY = centerY() - RADIUS - 42;
        tag(graphics, centerX() - titleWidth / 2 - 8, titleY - 4, centerX() + titleWidth / 2 + 8, titleY + 12);
        graphics.text(font, header, centerX() - titleWidth / 2, titleY, 0xFFFFFFFF, true);
        Component hint = carried.isEmpty() ? Component.translatable("screen.universalutilitybelt.radial_hint")
                : Component.literal("Click an empty slot to deposit or return your item");
        int iconSpace = carried.isEmpty() ? 0 : 20, textWidth = font.width(hint) + iconSpace;
        int left = centerX() - textWidth / 2, hintY = centerY() + RADIUS + 30;
        tag(graphics, left - 6, hintY - 6, left + textWidth + 6, hintY + 14);
        if (!carried.isEmpty()) {
            graphics.item(carried, left, hintY - 4);
            graphics.itemDecorations(font, carried, left, hintY - 4);
        }
        graphics.text(font, hint, left + iconSpace, hintY, 0xFFFFFFFF, true);
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        for (int i = 0; i < 9; i++) {
            int x = xFor(i), y = yFor(i);
            if (mx >= x && mx < x + BOX && my >= y && my < y + BOX) {
                ItemStack carried = Minecraft.getInstance().player == null ? ItemStack.EMPTY
                        : Minecraft.getInstance().player.getInventory().getItem(Minecraft.getInstance().player.getInventory().getSelectedSlot());
                if (inventory.getItem(i).isEmpty() && !carried.isEmpty()
                        && !(carried.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)) {
                    NeoForgeClientNetwork.depositToBeltSlot(i);
                    onClose();
                    return true;
                }
                if (i == activeSlot) {
                    NeoForgeClientNetwork.toggleBeltSlot(i, event.hasShiftDown());
                    activeSlot = -1;
                    activeHotbarSlot = -1;
                } else if (!inventory.getItem(i).isEmpty()) {
                    NeoForgeClientNetwork.toggleBeltSlot(i, event.hasShiftDown());
                    activeSlot = i;
                    Minecraft client = Minecraft.getInstance();
                    activeHotbarSlot = client.player == null ? -1 : client.player.getInventory().getSelectedSlot();
                }
                onClose();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
