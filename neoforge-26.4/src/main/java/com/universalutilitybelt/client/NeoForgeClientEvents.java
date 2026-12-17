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
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;

@EventBusSubscriber(modid = "universalutilitybelt", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class NeoForgeClientEvents {
    private static KeyMapping OPEN_BELT, DEPOSIT_HELD;

    private NeoForgeClientEvents() {}

    public static boolean openBeltKeyDown() { return OPEN_BELT != null && OPEN_BELT.consumeClick(); }
    public static boolean depositHeldKeyDown() { return DEPOSIT_HELD != null && DEPOSIT_HELD.consumeClick(); }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        OPEN_BELT = new KeyMapping("key.universalutilitybelt.open_belt",
                InputConstants.KEY_B,
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("universalutilitybelt", "controls")));
        event.register(OPEN_BELT);
        DEPOSIT_HELD = new KeyMapping("key.universalutilitybelt.deposit_held",
                InputConstants.KEY_G,
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("universalutilitybelt", "controls")));
        event.register(DEPOSIT_HELD);
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(NeoForgeContent.BELT_MENU.get(), NeoForgeBeltScreen::new);
    }

}
