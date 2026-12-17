package com.universalutilitybelt.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.universalutilitybelt.NeoForgeContent;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.registries.DependentDeferredRegister;

@EventBusSubscriber(modid = "universalutilitybelt", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class NeoForgeClientEvents {
    private static KeyMapping OPEN_BELT, DEPOSIT_HELD;
    private static final DependentDeferredRegister.MenuScreen SCREENS =
            DependentDeferredRegister.createMenuScreens("universalutilitybelt");

    private NeoForgeClientEvents() {}

    public static void register(IEventBus modBus) {
        SCREENS.registerScreen(NeoForgeContent.BELT_MENU, NeoForgeBeltScreen::new);
        SCREENS.register(modBus);
    }

    public static boolean openBeltKeyDown() { return OPEN_BELT != null && OPEN_BELT.consumeClick(); }
    public static boolean depositHeldKeyDown() { return DEPOSIT_HELD != null && DEPOSIT_HELD.consumeClick(); }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("universalutilitybelt", "controls"));
        OPEN_BELT = new KeyMapping("key.universalutilitybelt.open_belt", InputConstants.KEY_B, category);
        DEPOSIT_HELD = new KeyMapping("key.universalutilitybelt.deposit_held", InputConstants.KEY_G, category);
        event.register(OPEN_BELT);
        event.register(DEPOSIT_HELD);
    }
}
