package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeNetwork;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = "universalutilitybelt", value = Dist.CLIENT)
public final class NeoForgeClientTickEvents {
    private NeoForgeClientTickEvents() {}

    @SubscribeEvent
    public static void clientTick(ClientTickEvent.Post event) {
        if (Minecraft.getInstance().player != null) {
            if (NeoForgeClientEvents.openBeltKeyDown()) NeoForgeNetwork.openBelt();
            if (NeoForgeClientEvents.depositHeldKeyDown()) NeoForgeNetwork.depositHeld();
        }
    }
}
