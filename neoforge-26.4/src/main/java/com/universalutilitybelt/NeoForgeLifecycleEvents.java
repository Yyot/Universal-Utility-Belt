package com.universalutilitybelt;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/** Ensures a borrowed belt tool is returned before logout, death, or server shutdown. */
public final class NeoForgeLifecycleEvents {
    private NeoForgeLifecycleEvents() {}

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {\n        if (event.getEntity() instanceof ServerPlayer player) NeoForgeBorrowedToolManager.restore(player);\n    }\n\n    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) NeoForgeNetwork.returnBorrowedOnExit(player);
    }

    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) NeoForgeNetwork.returnBorrowedOnExit(player);
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        NeoForgeNetwork.returnAllOnShutdown(event.getServer());
    }
}
