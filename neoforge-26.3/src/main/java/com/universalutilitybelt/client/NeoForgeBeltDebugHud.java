package com.universalutilitybelt.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/** Compact live diagnostics overlay; F8 opens the full log and S hides the overlay. */
public final class NeoForgeBeltDebugHud {
    private static boolean enabled;
    private NeoForgeBeltDebugHud() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(NeoForgeBeltDebugHud::registerLayers);
    }

    private static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(Identifier.fromNamespaceAndPath("universalutilitybelt", "debug_live_log"),
                (graphics, deltaTracker) -> render(graphics));
    }

    private static void render(GuiGraphicsExtractor graphics) {
        Minecraft client = Minecraft.getInstance();
        if (!enabled || client.player == null || client.gui.screen() != null) return;

        var entries = com.universalutilitybelt.NeoForgeBeltDebugLog.snapshot();
        int visible = Math.min(8, entries.size());
        int x = 8, y = 8, width = 340, height = 22 + visible * 12;
        graphics.fill(x, y, x + width, y + height, 0xC9101115);
        graphics.fill(x, y, x + width, y + 2, 0xFFE0A34A);
        graphics.text(client.font, Component.literal("BELT LIVE DEBUG  •  F8: logs  •  S: hide"),
                x + 7, y + 6, 0xFFFFC46B, true);

        int start = Math.max(0, entries.size() - visible);
        for (int i = start, row = 0; i < entries.size(); i++, row++) {
            com.universalutilitybelt.NeoForgeBeltDebugLog.Entry entry = entries.get(i);
            int color = switch (entry.level()) {
                case ERROR -> 0xFFFF7777;
                case WARNING -> 0xFFFFD45E;
                case SUCCESS -> 0xFF8DFF9B;
                case INFO -> 0xFFE6E6E6;
            };
            String original = com.universalutilitybelt.NeoForgeBeltDebugLog.format(entry);
            String line = original;
            int maxWidth = width - 14;
            while (!line.isEmpty() && client.font.width(line) > maxWidth)
                line = line.substring(0, line.length() - 1);
            if (client.font.width(original) > maxWidth) line += "…";
            graphics.text(client.font, Component.literal(line), x + 7, y + 20 + row * 12, color, true);
        }
    }

    public static boolean toggle() { enabled = !enabled; return enabled; }
    public static boolean isEnabled() { return enabled; }
}
