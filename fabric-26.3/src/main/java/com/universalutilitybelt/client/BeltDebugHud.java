package com.universalutilitybelt.client;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;

/** Compact live diagnostic overlay, toggled with S and hidden while a screen is open. */
public final class BeltDebugHud {
    private static boolean enabled;

    private BeltDebugHud() {}

    public static void register() {
        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "debug_live_log"),
                (graphics, tickCounter) -> {
                    Minecraft client = Minecraft.getInstance();
                    if (!enabled || client.player == null || client.gui.screen() != null) return;

                    List<BeltDebugLog.Entry> entries = BeltDebugLog.snapshot();
                    int visible = Math.min(8, entries.size());
                    int x = 8, y = 8, width = 340;
                    int height = 22 + visible * 12;
                    graphics.fill(x, y, x + width, y + height, 0xC9101115);
                    graphics.fill(x, y, x + width, y + 2, 0xFFE0A34A);
                    graphics.text(client.font, Component.literal("BELT LIVE DEBUG  •  F8: logs  •  S: hide"),
                            x + 7, y + 6, 0xFFFFC46B, true);

                    int start = Math.max(0, entries.size() - visible);
                    for (int i = start, row = 0; i < entries.size(); i++, row++) {
                        BeltDebugLog.Entry entry = entries.get(i);
                        int color = switch (entry.level()) {
                            case ERROR -> 0xFFFF7777;
                            case WARNING -> 0xFFFFD45E;
                            case SUCCESS -> 0xFF8DFF9B;
                            case INFO -> 0xFFE6E6E6;
                        };
                        String original = BeltDebugLog.format(entry);
                        String line = original;
                        int maxWidth = width - 14;
                        while (!line.isEmpty() && client.font.width(line) > maxWidth)
                            line = line.substring(0, line.length() - 1);
                        if (line.length() < original.length()) line += "…";
                        graphics.text(client.font, Component.literal(line), x + 7, y + 20 + row * 12, color, true);
                    }
                });
    }

    public static boolean toggle() {
        enabled = !enabled;
        BeltDebugLog.add(enabled ? BeltDebugLog.Level.SUCCESS : BeltDebugLog.Level.INFO,
                "DebugHUD", enabled ? "Live diagnostic HUD enabled." : "Live diagnostic HUD hidden.");
        return enabled;
    }

    public static boolean isEnabled() { return enabled; }
}
