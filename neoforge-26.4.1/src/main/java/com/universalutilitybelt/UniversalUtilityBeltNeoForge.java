package com.universalutilitybelt;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * Native NeoForge 26.4.1 entrypoint with native mod-list configuration integration. Loader-specific registrations live here;
 * the Fabric entrypoint and its UI implementation remain unchanged.
 */
@Mod(UniversalUtilityBeltNeoForge.MOD_ID)
public final class UniversalUtilityBeltNeoForge {
    public static final String MOD_ID = "universalutilitybelt";

    public UniversalUtilityBeltNeoForge(IEventBus modEventBus, ModContainer modContainer) {
        NeoForgeBorrowedToolManager.register(modEventBus);
        NeoForgeContent.ITEMS.register(modEventBus);
        NeoForgeContent.MENUS.register(modEventBus);
        modEventBus.addListener(NeoForgeContent::addCreativeTab);
        modEventBus.addListener(NeoForgeNetwork::register);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(NeoForgeBeltRightClickHandler::onRightClickBlock);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(NeoForgeBeltRightClickHandler::onRightClickEntity);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(NeoForgeLifecycleEvents::onLogout);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(NeoForgeLifecycleEvents::onDeath);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(NeoForgeLifecycleEvents::onServerStopping);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(NeoForgeBorrowedToolManager::onPickup);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(NeoForgeServerTickEvents::onServerTick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(NeoForgeLifecycleEvents::onLogin);
        if (net.neoforged.fml.loading.FMLEnvironment.getDist() == net.neoforged.api.distmarker.Dist.CLIENT) {
            modContainer.registerExtensionPoint(IConfigScreenFactory.class,
                    (java.util.function.Supplier<IConfigScreenFactory>) () ->
                            (container, parent) -> new com.universalutilitybelt.client.NeoForgeBeltSettingsScreen(parent));
            com.universalutilitybelt.client.NeoForgeClientEvents.register(modEventBus);
        }
    }
}
