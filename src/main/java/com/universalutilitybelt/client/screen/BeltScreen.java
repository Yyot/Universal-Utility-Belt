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
 * Leather-and-gold utility belt inventory. Slot hitboxes are positioned by BeltContainer
 * to line up with the artwork, while vanilla renders the real item stacks above it.
 */
public class BeltScreen extends AbstractContainerScreen<BeltContainer> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID,
                    "textures/gui/belt_inventory.png");

    private static final int TEXTURE_WIDTH = 1536;
    private static final int TEXTURE_HEIGHT = 1024;

    public BeltScreen(BeltContainer menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 256;
        this.imageHeight = 171;
    }

    @Override
    protected void init() {
        super.init();
        // The title and inventory heading are already part of the artwork.
        this.titleLabelX = -1000;
        this.titleLabelY = -1000;
        this.inventoryLabelY = -1000;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        graphics.blit(GuiPipeline.TEXTURED, TEXTURE,
                this.leftPos, this.topPos, 0, 0,
                this.imageWidth, this.imageHeight,
                this.imageWidth, this.imageHeight,
                TEXTURE_WIDTH, TEXTURE_HEIGHT);
        super.extractRenderState(graphics);
    }
}
