package com.universalutilitybelt.client.screen;

import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.item.UtilityBeltItem;
import com.universalutilitybelt.network.ToggleActiveBeltSlotPayload;
import com.universalutilitybelt.network.DepositToBeltSlotPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Nine-position radial utility selector using the supplied leather pouch artwork.
 * The artwork is only the visual layer: each pouch remains a real clickable
 * belt slot, and item stacks are rendered over the matching pouch.
 */
public class RadialMenuScreen extends Screen {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "textures/gui/radial_menu.png");
    private static final int ART_WIDTH = 1536;
    private static final int ART_HEIGHT = 1024;

    // Pouch centers measured in the reference artwork, in slot order 1..9.
    private static final int[] ART_CENTER_X = {768, 984, 1077, 984, 768, 553, 445, 553, 768};
    private static final int[] ART_CENTER_Y = {201, 299, 511, 723, 817, 723, 511, 299, 511};
    private static final int HIT_HALF_WIDTH = 78;
    private static final int HIT_HALF_HEIGHT = 74;

    private final BeltInventory inventory;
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

    private int artworkWidth() {
        return Math.max(1, Math.min(768, Math.min(this.width - 24, (this.height - 16) * 3 / 2)));
    }

    private int artworkHeight() {
        return artworkWidth() * ART_HEIGHT / ART_WIDTH;
    }

    private int artworkLeft() {
        return (this.width - artworkWidth()) / 2;
    }

    private int artworkTop() {
        return (this.height - artworkHeight()) / 2;
    }

    private int slotCenterX(int slot) {
        return artworkLeft() + ART_CENTER_X[slot] * artworkWidth() / ART_WIDTH;
    }

    private int slotCenterY(int slot) {
        return artworkTop() + ART_CENTER_Y[slot] * artworkHeight() / ART_HEIGHT;
    }

    private int hitHalfWidth() {
        return Math.max(12, HIT_HALF_WIDTH * artworkWidth() / ART_WIDTH);
    }

    private int hitHalfHeight() {
        return Math.max(12, HIT_HALF_HEIGHT * artworkHeight() / ART_HEIGHT);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);

        int drawWidth = artworkWidth();
        int drawHeight = artworkHeight();
        graphics.blit(GuiPipeline.TEXTURED, TEXTURE,
                artworkLeft(), artworkTop(),
                0, 0, drawWidth, drawHeight,
                drawWidth, drawHeight, ART_WIDTH, ART_HEIGHT);

        Minecraft client = Minecraft.getInstance();
        ItemStack carried = client.player == null ? ItemStack.EMPTY
                : client.player.getInventory().getItem(client.player.getInventory().getSelectedSlot());

        for (int i = 0; i < 9; i++) {
            int centerX = slotCenterX(i);
            int centerY = slotCenterY(i);
            ItemStack stack = i == activeSlot && !carried.isEmpty()
                    ? carried : inventory.getItem(i);

            // Keep the currently borrowed tool visible in its original pouch.
            if (!stack.isEmpty()) {
                graphics.item(stack, centerX - 8, centerY - 8);
                graphics.itemDecorations(this.font, stack, centerX - 8, centerY - 8);
            }

            // Add a small live selection edge without covering the artwork.
            if (i == activeSlot) {
                int halfW = hitHalfWidth();
                int halfH = hitHalfHeight();
                graphics.fill(centerX - halfW, centerY - halfH,
                        centerX + halfW, centerY - halfH + 2, 0xFFFFD36A);
                graphics.fill(centerX - halfW, centerY + halfH - 2,
                        centerX + halfW, centerY + halfH, 0xFFFFD36A);
                graphics.fill(centerX - halfW, centerY - halfH,
                        centerX - halfW + 2, centerY + halfH, 0xFFFFD36A);
                graphics.fill(centerX + halfW - 2, centerY - halfH,
                        centerX + halfW, centerY + halfH, 0xFFFFD36A);
            }
        }
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        int mouseX = (int) event.x();
        int mouseY = (int) event.y();
        int halfW = hitHalfWidth();
        int halfH = hitHalfHeight();

        for (int i = 0; i < 9; i++) {
            int centerX = slotCenterX(i);
            int centerY = slotCenterY(i);
            if (mouseX >= centerX - halfW && mouseX < centerX + halfW
                    && mouseY >= centerY - halfH && mouseY < centerY + halfH) {
                Minecraft client = Minecraft.getInstance();
                ItemStack carried = client.player == null ? ItemStack.EMPTY
                        : client.player.getInventory().getItem(client.player.getInventory().getSelectedSlot());

                if (inventory.getItem(i).isEmpty() && !carried.isEmpty()
                        && !(carried.getItem() instanceof UtilityBeltItem)) {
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
                    activeHotbarSlot = client.player == null
                            ? -1 : client.player.getInventory().getSelectedSlot();
                }

                this.onClose();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
