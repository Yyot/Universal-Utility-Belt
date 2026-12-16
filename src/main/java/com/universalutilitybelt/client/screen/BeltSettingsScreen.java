package com.universalutilitybelt.client.screen;

import com.universalutilitybelt.client.BeltClientConfig;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.network.SetAutoReturnPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public class BeltSettingsScreen extends Screen {
    private final Screen parent;
    private final BeltInventory beltInventory;

    public BeltSettingsScreen(Screen parent, BeltInventory beltInventory) {
        super(Component.translatable("screen.universalutilitybelt.settings"));
        this.parent = parent;
        this.beltInventory = beltInventory;
    }

    private Component slotLabel(int slot, ItemStack stack) {
        if (stack.isEmpty()) return Component.literal((slot + 1) + ". Empty");
        String status = BeltClientConfig.autoReturn(slot) ? "ON" : "OFF";
        return Component.literal((slot + 1) + ". " + stack.getHoverName().getString() + " — Auto Return: " + status);
    }

    @Override
    protected void init() {
        int center = width / 2;
        int startY = Math.max(34, height / 2 - 112);
        // Tighten the rows on short screens so the Done button stays visible.
        int rowStep = Math.min(22, (height - startY - 24) / 9);
        for (int i = 0; i < 9; i++) {
            final int slot = i;
            ItemStack stack = beltInventory == null ? ItemStack.EMPTY : beltInventory.getItem(i).copy();
            Button button = addRenderableWidget(Button.builder(slotLabel(slot, stack), b -> {
                boolean enabled = !BeltClientConfig.autoReturn(slot);
                BeltClientConfig.setAutoReturn(slot, enabled);
                if (Minecraft.getInstance().player != null)
                    ClientPlayNetworking.send(new SetAutoReturnPayload(slot, enabled));
                b.setMessage(slotLabel(slot, stack));
            }).bounds(center - 145, startY + i * rowStep, 290, rowStep - 1).build());
            button.active = !stack.isEmpty();
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"),
                b -> Minecraft.getInstance().gui.setScreen(parent))
                .bounds(center - 100, startY + 9 * rowStep + 2, 200, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        g.text(font, title, width / 2 - font.width(title) / 2, 12, 0xFFFFFFFF, true);
        Component hint = Component.literal("Choose Auto Return separately for each occupied belt slot.");
        g.text(font, hint, width / 2 - font.width(hint) / 2, 25, 0xFFCCCCCC, false);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}