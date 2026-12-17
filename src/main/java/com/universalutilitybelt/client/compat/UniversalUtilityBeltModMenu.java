package com.universalutilitybelt.client.compat;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import com.universalutilitybelt.client.screen.BeltSettingsScreen;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Optional Mod Menu integration. Kept in its own client-only class so the
 * dedicated server never needs to load Mod Menu classes.
 */
@Environment(EnvType.CLIENT)
public final class UniversalUtilityBeltModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> new BeltSettingsScreen(parent, null);
    }
}
