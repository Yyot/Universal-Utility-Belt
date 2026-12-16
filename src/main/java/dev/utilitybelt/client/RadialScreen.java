package dev.utilitybelt.client;

import dev.utilitybelt.storage.BeltContents;
import dev.utilitybelt.tools.UtilityItemRules;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public final class RadialScreen extends Screen {
    private final ItemStack belt;
    private final List<Integer> available = new ArrayList<>();

    public RadialScreen(ItemStack belt) {
        super(Component.literal("Utility Selection"));
        this.belt = belt;
        BeltContents contents = belt.getOrDefault(BeltContents.COMPONENT, BeltContents.empty());
        for (int i = 0; i < BeltContents.SIZE; i++) {
            if (UtilityItemRules.isAllowed(contents.get(i))) available.add(i);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        int cx = width / 2;
        int cy = height / 2;
        graphics.fill(cx - 110, cy - 80, cx + 110, cy + 80, 0xD0101010);
        graphics.centeredText(font, title, cx, cy - 68, 0xFFFFFFFF);
        if (available.isEmpty()) {
            graphics.centeredText(font, Component.literal("Your belt is empty"), cx, cy, 0xFFAAAAAA);
        } else {
            BeltContents contents = belt.getOrDefault(BeltContents.COMPONENT, BeltContents.empty());
            for (int n = 0; n < available.size(); n++) {
                int x = cx - 90 + (n % 3) * 62;
                int y = cy - 35 + (n / 3) * 42;
                ItemStack stack = contents.get(available.get(n));
                graphics.fill(x, y, x + 34, y + 34, 0xFF555555);
                graphics.item(stack, x + 9, y + 9);
                graphics.text(font, Integer.toString(n + 1), x + 2, y + 2, 0xFFFFFFFF);
            }
        }
        graphics.centeredText(font, Component.literal("Press 1–9 to choose · ESC to cancel"),
                cx, cy + 66, 0xFFCCCCCC);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_9) {
            int index = keyCode - GLFW.GLFW_KEY_1;
            if (index < available.size()) {
                ItemStack stack = belt.getOrDefault(BeltContents.COMPONENT, BeltContents.empty())
                        .get(available.get(index));
                minecraft.player.displayClientMessage(
                        Component.literal("Selected: " + stack.getHoverName().getString()), true);
                minecraft.setScreenAndShow(null);
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
