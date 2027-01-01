package com.universalutilitybelt.client.compat;

import com.universalutilitybelt.api.client.BeltConfigScreenProvider;
import com.universalutilitybelt.client.screen.BeltSettingsScreen;
import net.minecraft.client.gui.screens.Screen;

/** Default implementation of the public configuration-screen API. */
public final class UniversalUtilityBeltConfigScreenProvider implements BeltConfigScreenProvider {
    @Override
    public Screen createConfigScreen(Screen parent) {
        return new BeltSettingsScreen(parent, null);
    }
}
