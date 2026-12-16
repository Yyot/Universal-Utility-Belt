package dev.utilitybelt.client;

import dev.utilitybelt.storage.BeltContents;
import dev.utilitybelt.tools.UtilityItemRules;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public final class BeltScreen extends Screen {
    private final ItemStack belt;
    private final List<ItemStack> slots = new ArrayList<>();
    private int selected = -1;
    private static final int SLOT = 18;

    public BeltScreen(ItemStack belt) {
        super(Component.literal("Universal Utility Belt"));
        this.belt = belt;
        BeltContents contents = belt.getOrDefault(BeltContents.COMPONENT, BeltContents.empty());
        for (int i = 0; i < BeltContents.SIZE; i++) slots.add(contents.get(i));
    }

    @Override
    protected void init() {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        int left = (width - 176) / 2;
        int top = (height - 90) / 2;
        graphics.fill(left, top, left + 176, top + 90, 0xE0101010);
        graphics.centeredText(font, title, width / 2, top + 8, 0xFFFFFFFF);
        graphics.text(font, "9 utility slots", left + 8, top + 25, 0xFFC0C0C0);
        for (int i = 0; i < 9; i++) {
            int x = left + 8 + i * SLOT;
            int y = top + 45;
            graphics.fill(x, y, x + 16, y + 16, i == selected ? 0xFFB58B45 : 0xFF555555);
            graphics.item(slots.get(i), x, y);
            graphics.itemDecorations(font, slots.get(i), x, y);
        }
        graphics.centeredText(font, Component.literal("Click a slot, then press 1–9 to assign from hotbar"),
                width / 2, top + 70, 0xFFDDDDDD);
        graphics.centeredText(font, Component.literal("DELETE clears selected slot · ESC closes"),
                width / 2, top + 80, 0xFFAAAAAA);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int left = (width - 176) / 2;
            int top = (height - 90) / 2;
            for (int i = 0; i < 9; i++) {
                int x = left + 8 + i * SLOT;
                if (event.x() >= x && event.x() < x + 16
                        && event.y() >= top + 45 && event.y() < top + 61) {
                    selected = i;
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_9 && selected >= 0) {
            var player = minecraft.player;
            if (player == null) return true;
            int hotbarIndex = keyCode - GLFW.GLFW_KEY_1;
            ItemStack fromHotbar = player.getInventory().getItem(hotbarIndex);
            if (fromHotbar.isEmpty() || !UtilityItemRules.isAllowed(fromHotbar)) {
                player.displayClientMessage(Component.literal("That item is not allowed in the Utility Belt."), true);
                return true;
            }
            ItemStack old = slots.get(selected);
            slots.set(selected, fromHotbar.copy());
            player.getInventory().setItem(hotbarIndex, old);
            save();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DELETE && selected >= 0) {
            slots.set(selected, ItemStack.EMPTY);
            save();
            return true;
        }
        return super.keyPressed(event);
    }

    private void save() {
        belt.set(BeltContents.COMPONENT, new BeltContents(slots));
    }

    @Override
    public void onClose() {
        save();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
