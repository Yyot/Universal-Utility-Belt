package com.universalutilitybelt.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Settings screen matching the Fabric Auto Return setting without changing belt/radial UI. */
public final class NeoForgeBeltSettingsScreen extends Screen {
    public NeoForgeBeltSettingsScreen() {
        super(Component.translatable("screen.universalutilitybelt.settings"));
    }

    @Override
    protected void init() {
        int center = width / 2;
        int top = height / 2 - 24;
        addRenderableWidget(Button.builder(autoReturnLabel(), button -> {
            NeoForgeClientConfig.setAutoReturn(!NeoForgeClientConfig.autoReturn());
            button.setMessage(autoReturnLabel());
        }).bounds(center - 100, top, 200, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
                .bounds(center - 100, top + 42, 200, 20).build());
    }

    private static Component autoReturnLabel() {
        return Component.translatable(NeoForgeClientConfig.autoReturn()
                ? "settings.universalutilitybelt.auto_return_on"
                : "settings.universalutilitybelt.auto_return_off");
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.text(font, title, width / 2 - font.width(title) / 2, height / 2 - 58, 0xFFFFFFFF, true);
        Component hint = Component.translatable("settings.universalutilitybelt.auto_return_hint");
        int maxWidth = Math.max(120, Math.min(280, width - 24));
        int y = height / 2 + 8;
        for (Component line : font.split(hint, maxWidth)) {
            graphics.text(font, line, width / 2 - font.width(line) / 2, y, 0xFFB0B0B0, false);
            y += font.lineHeight;
        }
    }
}
