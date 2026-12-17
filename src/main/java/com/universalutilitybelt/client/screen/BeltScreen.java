package com.universalutilitybelt.client.screen;

import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.inventory.BeltContainer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/**
 * Leather-and-gold utility belt inventory. Minecraft 26.4 fixes the container
 * dimensions, so the source artwork and slot coordinates are scaled to that layout.
 */
public class BeltScreen extends AbstractContainerScreen<BeltContainer> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID,
                    "textures/gui/belt_inventory.png");

    private static final int TEXTURE_WIDTH = 1536;
    private static final int TEXTURE_HEIGHT = 1024;
    private static final int ART_WIDTH = 176;
    private static final int ART_HEIGHT = 117;

    public BeltScreen(BeltContainer menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void init() {
        super.init();
        // The title and inventory heading are already part of the artwork.
        this.titleLabelX = -1000;
        this.titleLabelY = -1000;
        // Center the vanilla "Inventory" heading in the label panel of the artwork.
        this.inventoryLabelX = (ART_WIDTH - this.font.width(Component.translatable("container.inventory"))) / 2;
        this.inventoryLabelY = 29;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        graphics.blit(GuiPipeline.TEXTURED, TEXTURE,
                this.leftPos, this.topPos, 0, 0,
                ART_WIDTH, ART_HEIGHT,
                ART_WIDTH, ART_HEIGHT,
                TEXTURE_WIDTH, TEXTURE_HEIGHT);
        super.extractRenderState(graphics);
    }
}
