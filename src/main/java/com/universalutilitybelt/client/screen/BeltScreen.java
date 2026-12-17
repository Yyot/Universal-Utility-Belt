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
 * Belt inventory GUI using the supplied stitched-leather inventory artwork.
 * The menu slots are positioned independently over the artwork so every
 * pouch and inventory cell remains a real, interactive Minecraft slot.
 */
public class BeltScreen extends AbstractContainerScreen<BeltContainer> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "textures/gui/belt_inventory.png");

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
        // The reference artwork already contains both labels.
        this.titleLabelX = -10000;
        this.titleLabelY = -10000;
        this.inventoryLabelY = -10000;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        graphics.blit(GuiPipeline.TEXTURED, TEXTURE,
                this.leftPos, this.topPos,
                0, 0, this.imageWidth, this.imageHeight,
                this.imageWidth, this.imageHeight,
                TEXTURE_WIDTH, TEXTURE_HEIGHT);
        super.extractRenderState(graphics);
    }
}
