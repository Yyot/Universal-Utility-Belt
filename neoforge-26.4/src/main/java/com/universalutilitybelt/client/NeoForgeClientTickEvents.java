package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeNetwork;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class NeoForgeClientTickEvents {
    private NeoForgeClientTickEvents() {}

    public static void clientTick(ClientTickEvent.Post event) {
        if (Minecraft.getInstance().player == null) return;
        if (NeoForgeClientEvents.openBeltKeyDown()) NeoForgeNetwork.openBelt();
        if (NeoForgeClientEvents.depositHeldKeyDown()) NeoForgeNetwork.depositHeld();
    }
}
