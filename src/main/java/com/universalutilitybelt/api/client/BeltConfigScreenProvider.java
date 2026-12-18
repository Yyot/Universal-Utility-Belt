package com.universalutilitybelt.api.client;

import net.minecraft.client.gui.screens.Screen;

/**
 * Public client API for opening Universal Utility Belt's configuration screen.
 *
 * <p>Third-party mod managers can discover implementations through Fabric's
 * {@code universalutilitybelt:config} entrypoint. The API intentionally exposes
 * the existing screen instead of introducing a second configuration UI.</p>
 */
@FunctionalInterface
public interface BeltConfigScreenProvider {
    /** Fabric entrypoint key used to discover this provider. */
    String ENTRYPOINT = "universalutilitybelt:config";

    /** Current version of this small integration contract. */
    int API_VERSION = 1;

    /**
     * Creates the belt configuration screen.
     *
     * @param parent screen to return to when the user presses Done
     * @return the existing Universal Utility Belt settings screen
     */
    Screen createConfigScreen(Screen parent);
}
