package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeBeltMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

public final class NeoForgeBeltScreen extends AbstractContainerScreen<NeoForgeBeltMenu> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath("universalutilitybelt", "textures/gui/belt.png");

    public NeoForgeBeltScreen(NeoForgeBeltMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
        titleLabelY = 6;
        inventoryLabelX = 6 + (56 - font.width(Component.translatable("container.inventory"))) / 2;
        inventoryLabelY = 40;
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0, 0,
                imageWidth, 132, imageWidth, 132, 176, 132);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.text(font, title, leftPos + titleLabelX, topPos + titleLabelY, 0xFFFFFFFF, true);
        graphics.text(font, Component.translatable("container.inventory"),
                leftPos + inventoryLabelX, topPos + inventoryLabelY, 0xFFFFFFFF, true);
    }
}
