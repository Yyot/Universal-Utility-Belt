package com.universalutilitybelt.client.screen;

import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.network.ToggleActiveBeltSlotPayload;
import com.universalutilitybelt.network.DepositToBeltSlotPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.client.Minecraft;

/** Nine-position radial utility selector using the matching leather pouch artwork. */
public class RadialMenuScreen extends Screen {
    private final BeltInventory inventory;
    private static final int RADIUS = 75;
    private static final int BOX = 36;
    private static final int ART_WIDTH = 384;
    private static final int ART_HEIGHT = 256;
    private static final int TEXTURE_WIDTH = 1536;
    private static final int TEXTURE_HEIGHT = 1024;
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID,
                    "textures/gui/radial.png");

    private static int activeSlot = -1;
    private static int activeHotbarSlot = -1;
    private static ItemStack activeStack = ItemStack.EMPTY;
    private static final String BORROWED_TRACKING_KEY = "universalutilitybelt_borrowed_id";

    private static boolean isTrackedBorrowed(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && !data.copyTag().getString(BORROWED_TRACKING_KEY).orElse("").isEmpty();
    }

    public RadialMenuScreen(BeltInventory inventory) {
        super(Component.translatable("screen.universalutilitybelt.radial"));
        this.inventory = inventory;
        Minecraft client = Minecraft.getInstance();
        if (activeSlot >= 0 && client.player != null
                && client.player.getInventory().getSelectedSlot() != activeHotbarSlot) {
            activeSlot = -1;
            activeHotbarSlot = -1;
            activeStack = ItemStack.EMPTY;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int centerX() { return this.width / 2; }
    private int centerY() { return this.height / 2; }

    private int xFor(int slot) {
        return slot == 8 ? centerX() - BOX / 2
                : centerX() + (int) (Math.cos(-Math.PI / 2 + slot * Math.PI / 4) * RADIUS) - BOX / 2;
    }

    private int yFor(int slot) {
        return slot == 8 ? centerY() - BOX / 2
                : centerY() + (int) (Math.sin(-Math.PI / 2 + slot * Math.PI / 4) * RADIUS) - BOX / 2;
    }

    private void drawFrame(GuiGraphicsExtractor graphics, int x, int y, int color, int thickness) {
        graphics.fill(x, y, x + BOX, y + thickness, color);
        graphics.fill(x, y + BOX - thickness, x + BOX, y + BOX, color);
        graphics.fill(x, y, x + thickness, y + BOX, color);
        graphics.fill(x + BOX - thickness, y, x + BOX, y + BOX, color);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);

        int artLeft = centerX() - ART_WIDTH / 2;
        int artTop = centerY() - ART_HEIGHT / 2;
        graphics.blit(GuiPipeline.TEXTURED, TEXTURE,
                artLeft, artTop, 0, 0,
                ART_WIDTH, ART_HEIGHT,
                ART_WIDTH, ART_HEIGHT,
                TEXTURE_WIDTH, TEXTURE_HEIGHT);

        Minecraft client = Minecraft.getInstance();
        ItemStack carried = client.player == null ? ItemStack.EMPTY
                : client.player.getInventory().getItem(client.player.getInventory().getSelectedSlot());

        for (int i = 0; i < 9; i++) {
            int x = xFor(i);
            int y = yFor(i);

            // The center pouch doubles as the live-hand preview while an item is borrowed.
            ItemStack stack = i == 8 && !carried.isEmpty() ? carried : inventory.getItem(i);
            if (!stack.isEmpty()) {
                graphics.item(stack, x + 10, y + 10);
                graphics.itemDecorations(this.font, stack, x + 10, y + 10);
            }

            // The source art depicts slot 3 selected; neutralize that sample border
            // unless slot 3 is actually active, then draw the live selection frame.
            if (i == 2 && activeSlot != 2) {
                drawFrame(graphics, x, y, 0xFF38241E, 4);
            }
            if (i == activeSlot) {
                drawFrame(graphics, x, y, 0xFFFFD36A, 3);
            }
        }
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        for (int i = 0; i < 9; i++) {
            int x = xFor(i), y = yFor(i);
            if (mx >= x && mx < x + BOX && my >= y && my < y + BOX) {
                ItemStack carried = Minecraft.getInstance().player == null ? ItemStack.EMPTY
                        : Minecraft.getInstance().player.getInventory().getItem(
                                Minecraft.getInstance().player.getInventory().getSelectedSlot());

                if (inventory.getItem(i).isEmpty() && !carried.isEmpty()
                        && !(carried.getItem() instanceof com.universalutilitybelt.item.UtilityBeltItem)) {
                    ClientPlayNetworking.send(new DepositToBeltSlotPayload(i));
                    this.onClose();
                    return true;
                }

                if (i == activeSlot) {
                    ClientPlayNetworking.send(new ToggleActiveBeltSlotPayload(i, event.hasShiftDown()));
                    activeSlot = -1;
                    activeHotbarSlot = -1;
                    activeStack = ItemStack.EMPTY;
                } else if (!inventory.getItem(i).isEmpty()) {
                    ClientPlayNetworking.send(new ToggleActiveBeltSlotPayload(i, event.hasShiftDown()));
                    activeSlot = i;
                    activeStack = ItemStack.EMPTY;
                    Minecraft client = Minecraft.getInstance();
                    activeHotbarSlot = client.player == null ? -1
                            : client.player.getInventory().getSelectedSlot();
                }

                this.onClose();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
