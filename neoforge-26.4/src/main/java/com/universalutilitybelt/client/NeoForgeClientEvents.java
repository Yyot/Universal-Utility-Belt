package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeContent;
import com.universalutilitybelt.NeoForgeNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = "universalutilitybelt", value = Dist.CLIENT)
public final class NeoForgeClientEvents {
    private static KeyMapping OPEN_BELT;

    private NeoForgeClientEvents() {}

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        OPEN_BELT = new KeyMapping("key.universalutilitybelt.open_belt",
                KeyConflictContext.IN_GAME, KeyModifier.NONE, GLFW.GLFW_KEY_B,
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("universalutilitybelt", "controls")));
        event.register(OPEN_BELT);
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(NeoForgeContent.BELT_MENU.get(), NeoForgeBeltScreen::new);
    }

    @SubscribeEvent
    public static void clientTick(ClientTickEvent.Post event) {
        if (OPEN_BELT != null && Minecraft.getInstance().player != null && OPEN_BELT.consumeClick()) {
            NeoForgeNetwork.openBelt();
        }
    }
}
