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
 * Utility belt inventory using the artwork supplied in belt_screen.zip.
 * The texture is extracted from belt_screen.zip and authored at the GUI's native 176x132 pixel size.
 */
public class BeltScreen extends AbstractContainerScreen<BeltContainer> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID,
                    "textures/gui/belt.png");

    private static final int TEXTURE_WIDTH = 176;
    private static final int TEXTURE_HEIGHT = 132;

    public BeltScreen(BeltContainer menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void init() {
        super.init();
        // Both labels are drawn by the supplied artwork; hide the vanilla title.
        this.titleLabelX = -1000;
        this.titleLabelY = -1000;

        // Center "Inventory" in the framed heading box in the supplied artwork.
        this.inventoryLabelX =
                (TEXTURE_WIDTH - this.font.width(Component.translatable("container.inventory"))) / 2;
        this.inventoryLabelY = 38;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        graphics.blit(GuiPipeline.TEXTURED, TEXTURE,
                this.leftPos, this.topPos, 0, 0,
                TEXTURE_WIDTH, TEXTURE_HEIGHT,
                TEXTURE_WIDTH, TEXTURE_HEIGHT,
                TEXTURE_WIDTH, TEXTURE_HEIGHT);
        super.extractRenderState(graphics);
    }
}
