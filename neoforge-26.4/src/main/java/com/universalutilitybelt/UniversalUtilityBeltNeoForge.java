package com.universalutilitybelt;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/**
 * NeoForge 26.4 entrypoint.
 *
 * This isolated bootstrap intentionally does not yet register gameplay systems.
 * The existing Fabric implementation remains the behavioral reference while
 * loader-specific registration, networking, and event adapters are ported.
 */
@Mod(UniversalUtilityBeltNeoForge.MOD_ID)
public final class UniversalUtilityBeltNeoForge {
    public static final String MOD_ID = "universalutilitybelt";

    public UniversalUtilityBeltNeoForge(IEventBus modEventBus) {
        // NeoForge-specific registrations will be added incrementally.
    }
}
