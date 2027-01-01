package com.universalutilitybelt.client.compat;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Optional Mod Menu adapter. The screen itself is supplied by the public
 * config-screen provider API, so every integration opens the same UI.
 */
@Environment(EnvType.CLIENT)
public final class UniversalUtilityBeltModMenu implements ModMenuApi {
    private final UniversalUtilityBeltConfigScreenProvider configScreenProvider =
            new UniversalUtilityBeltConfigScreenProvider();

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return configScreenProvider::createConfigScreen;
    }
}
