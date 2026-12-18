package com.universalutilitybelt;

import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Runs borrowed-item lifecycle checks after each server tick. */
public final class NeoForgeServerTickEvents {
    private NeoForgeServerTickEvents() {}
    public static void onServerTick(ServerTickEvent.Post event) {
        for (var player : event.getServer().getPlayerList().getPlayers()) {
            NeoForgeNetwork.tick(player);
        }
    }
}
