package com.universalutilitybelt.client.screen;

import com.universalutilitybelt.inventory.BeltContainer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Side-by-side belt and player inventory screen. */
public class BeltScreen extends AbstractContainerScreen<BeltContainer> {

    private static final int LEATHER = 0xFF302016;
    private static final int PANEL = 0xFF49301F;
    private static final int EDGE = 0xFFC18A52;
    private static final int GOLD = 0xFFFFD36B;

    public BeltScreen(BeltContainer menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 356;
        this.imageHeight = 142;
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = (this.imageWidth - this.font.width(this.title)) / 2;
        this.titleLabelY = 6;
        this.inventoryLabelX = 182;
        this.inventoryLabelY = 24;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int x = this.leftPos;
        int y = this.topPos;

        // Full leather backing with separate framed belt and player-inventory panels.
        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, LEATHER);
        graphics.fill(x + 7, y + 20, x + 77, y + 132, PANEL);
        graphics.fill(x + 173, y + 20, x + 349, y + 132, PANEL);

        // Warm borders echo the finalized belt UI without changing its design.
        graphics.fill(x + 7, y + 20, x + 77, y + 21, EDGE);
        graphics.fill(x + 7, y + 131, x + 77, y + 132, EDGE);
        graphics.fill(x + 7, y + 20, x + 8, y + 132, EDGE);
        graphics.fill(x + 76, y + 20, x + 77, y + 132, EDGE);
        graphics.fill(x + 173, y + 20, x + 349, y + 21, EDGE);
        graphics.fill(x + 173, y + 131, x + 349, y + 132, EDGE);
        graphics.fill(x + 173, y + 20, x + 174, y + 132, EDGE);
        graphics.fill(x + 348, y + 20, x + 349, y + 132, EDGE);

        super.extractRenderState(graphics);

        graphics.text(this.font, this.title,
                x + this.titleLabelX, y + this.titleLabelY, GOLD, true);
        graphics.text(this.font, Component.literal("BELT SLOTS"),
                x + 15, y + 24, GOLD, true);
        graphics.text(this.font, Component.translatable("container.inventory"),
                x + this.inventoryLabelX, y + this.inventoryLabelY, GOLD, true);
    }
}
