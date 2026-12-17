package com.universalutilitybelt.client;

import com.universalutilitybelt.inventory.BeltInventory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

/** Inventory-style 3x3 display of the player's current utility belt contents. */
public final class BeltHud {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("universalutilitybelt", "belt_inventory_hud");

    private BeltHud() {}

    public static void register() {
        // Attach after the hotbar so the panel shares vanilla's HUD visibility rules.
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, ID, BeltHud::render);
    }

    private static void render(GuiGraphicsExtractor graphics) {
        if (!BeltClientConfig.beltHudEnabled()) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;

        BeltInventory belt = UniversalUtilityBeltClient.findBelt(client);
        if (belt == null) return;

        int left = 8;
        int top = Math.max(8, graphics.guiHeight() / 2 - 45);
        int width = 66;
        int height = 88;

        // Dark leather inventory panel with a warm stitched-looking edge.
        graphics.fill(left, top, left + width, top + height, 0xD91B120D);
        graphics.fill(left, top, left + width, top + 1, 0xFFE0B36F);
        graphics.fill(left, top + height - 1, left + width, top + height, 0xFF8B5A32);
        graphics.fill(left, top, left + 1, top + height, 0xFF8B5A32);
        graphics.fill(left + width - 1, top, left + width, top + height, 0xFF8B5A32);
        graphics.text(client.font, Component.literal("BELT"), left + 5, top + 4, 0xFFFFD77A, true);

        for (int slot = 0; slot < 9; slot++) {
            int col = slot % 3;
            int row = slot / 3;
            int x = left + 6 + col * 18;
            int y = top + 20 + row * 18;
            graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF49301F);
            graphics.outline(x - 1, y - 1, 18, 18, 0xFF9B7046);

            ItemStack stack = belt.getItem(slot);
            if (!stack.isEmpty()) {
                graphics.item(stack, x, y);
                graphics.itemDecorations(client.font, stack, x, y);
            }
            // A numbered corner marker keeps the item-to-slot mapping obvious.
            graphics.fill(x - 1, y - 1, x + 7, y + 7, 0xD9000000);
            graphics.text(client.font, Component.literal(Integer.toString(slot + 1)),
                    x, y - 1, 0xFFFFD77A, false);
        }
    }
}
