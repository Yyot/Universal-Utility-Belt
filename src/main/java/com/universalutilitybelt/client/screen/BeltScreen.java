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
 * Belt inventory GUI. Uses the 26.4 GuiGraphicsExtractor pipeline.
 * Visually distinct from the player inventory via a custom background texture.
 */
public class BeltScreen extends AbstractContainerScreen<BeltContainer> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "textures/gui/belt.png");

    public BeltScreen(BeltContainer menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = (this.imageWidth - this.font.width(this.title)) / 2;
        this.titleLabelY = 6;
        this.inventoryLabelX = (this.imageWidth - this.font.width(Component.translatable("container.inventory"))) / 2;
        this.inventoryLabelY = 36;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        // 26.4: render background via GuiGraphicsExtractor
        graphics.blit(GuiPipeline.TEXTURED, TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, 132, this.imageWidth, 132, 176, 132);
        super.extractRenderState(graphics);

        // Repaint only the two GUI labels in a high-contrast color for the dark leather background.
        graphics.text(this.font, this.title,
                this.leftPos + this.titleLabelX, this.topPos + this.titleLabelY,
                0xFFFFFFFF, true);
        graphics.text(this.font, Component.translatable("container.inventory"),
                this.leftPos + this.inventoryLabelX, this.topPos + this.inventoryLabelY,
                0xFFFFFFFF, true);
    }
}
