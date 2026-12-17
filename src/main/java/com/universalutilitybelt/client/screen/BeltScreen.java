package com.universalutilitybelt.client.screen;

import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.inventory.BeltContainer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/** The finalized leather utility-belt inventory, matching the supplied Claude design. */
public class BeltScreen extends AbstractContainerScreen<BeltContainer> {

    private static final Identifier BACKGROUND = Identifier.fromNamespaceAndPath(
            UniversalUtilityBelt.MOD_ID, "textures/gui/belt.png");

    public BeltScreen(BeltContainer menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 166);
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = (this.imageWidth - this.font.width(this.title)) / 2;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 40;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        graphics.blit(GuiPipeline.TEXTURED, BACKGROUND,
                this.leftPos, this.topPos,
                0, 0, this.imageWidth, this.imageHeight,
                this.imageWidth, this.imageHeight,
                this.imageWidth, this.imageHeight);
        super.extractRenderState(graphics);
    }
}
