package com.universalutilitybelt.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.universalutilitybelt.NeoForgeContent;
import com.universalutilitybelt.NeoForgeSelectHotbarSlotPayload;
import com.universalutilitybelt.NeoForgeRecoverCachedForPickResultPayload;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import com.universalutilitybelt.NeoForgeNetwork;
import com.universalutilitybelt.NeoForgeBeltDebugLog;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.InputEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

public final class NeoForgeClientEvents {
    private static KeyMapping OPEN_BELT, DEPOSIT_HELD, RADIAL_MENU, TOGGLE_POWER, RECOVER_BORROWED, OPEN_SETTINGS, OPEN_DEBUG, TOGGLE_SCREEN_TRACE;
    private static boolean powerEnabled = true;

    private NeoForgeClientEvents() {}

    public static void register(IEventBus modBus) {
        NeoForgeBeltDebugHud.register(modBus);
        modBus.addListener(NeoForgeClientEvents::registerScreens);
        modBus.addListener(NeoForgeClientEvents::registerKeys);
        modBus.addListener(NeoForgeClientEvents::registerClientPayloads);
        modBus.addListener(NeoForgeClientEvents::registerPickResultHandler);
        NeoForge.EVENT_BUS.addListener(NeoForgeClientTickEvents::clientTick);
        NeoForge.EVENT_BUS.addListener(NeoForgeClientEvents::onAttackInput);
        NeoForge.EVENT_BUS.addListener(NeoForgeClientEvents::onMouseButtonPre);
        NeoForge.EVENT_BUS.addListener(NeoForgeClientEvents::onRightClickBlock);
    }

    /** Observe placement before vanilla can consume the final BlockItem. */
    private static void onRightClickBlock(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!event.getLevel().isClientSide() || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        if (event.getItemStack().getItem() instanceof net.minecraft.world.item.BlockItem) {
            NeoForgeBeltToolUseHandler.markBlockPlacementAttempt();
            return;
        }
        NeoForgeBeltToolUseHandler.markNativeRightClickAttempt(event.getItemStack());
    }

    private static void registerClientPayloads(RegisterClientPayloadHandlersEvent event) {
        event.register(com.universalutilitybelt.NeoForgeDepositResultPayload.TYPE, (payload, context) -> {
            NeoForgeRadialScreen.onDepositResult(payload.containerId(), payload.slot(), payload.success());
            com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                    payload.success() ? com.universalutilitybelt.NeoForgeBeltDebugLog.Level.SUCCESS
                            : com.universalutilitybelt.NeoForgeBeltDebugLog.Level.WARNING,
                    "Radial", "SERVER_DEPOSIT slot=" + (payload.slot() + 1)
                            + " result=" + (payload.success() ? "accepted" : "rejected"));
        });
        event.register(NeoForgeSelectHotbarSlotPayload.TYPE, (payload, context) -> {
            if (Minecraft.getInstance().player != null && payload.slot() >= 0 && payload.slot() < 9)
                Minecraft.getInstance().player.getInventory().setSelectedSlot(payload.slot());
        });
    }

    private static void registerPickResultHandler(RegisterClientPayloadHandlersEvent event) {
        event.register(NeoForgeRecoverCachedForPickResultPayload.TYPE, (payload, context) -> {
            Minecraft client = Minecraft.getInstance();
            // Recovery consumes this click; only replay vanilla Pick Block when nothing was recovered.
            if (!payload.recovered() && client.player != null && client.gui.screen() == null)
                KeyMapping.click(client.options.keyPickItem.getKey());
        });
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(NeoForgeContent.BELT_MENU.get(), NeoForgeBeltScreen::new);
    }

    public static boolean openBeltKeyDown() { return OPEN_BELT != null && OPEN_BELT.consumeClick(); }
    public static boolean depositHeldKeyDown() { return DEPOSIT_HELD != null && DEPOSIT_HELD.consumeClick(); }
    public static boolean radialMenuKeyDown() { return RADIAL_MENU != null && RADIAL_MENU.consumeClick(); }
    public static boolean radialMenuMatches(KeyEvent event) { return RADIAL_MENU != null && RADIAL_MENU.matches(event); }
    public static boolean togglePowerKeyDown() { return TOGGLE_POWER != null && TOGGLE_POWER.consumeClick(); }
    public static boolean recoverBorrowedKeyDown() { return RECOVER_BORROWED != null && RECOVER_BORROWED.consumeClick(); }
    public static boolean openSettingsKeyDown() { return OPEN_SETTINGS != null && OPEN_SETTINGS.consumeClick(); }
    public static boolean openDebugKeyDown() { return OPEN_DEBUG != null && OPEN_DEBUG.consumeClick(); }
    public static boolean toggleScreenTraceKeyDown() { return TOGGLE_SCREEN_TRACE != null && TOGGLE_SCREEN_TRACE.consumeClick(); }
    public static void openSettings() { Minecraft.getInstance().gui.setScreen(new NeoForgeBeltSettingsScreen(null)); }
    public static boolean powerEnabled() { return NeoForgeClientConfig.beltEnabled(); }
    public static void setPowerEnabled(boolean enabled) { powerEnabled = enabled; NeoForgeClientConfig.setBeltEnabled(enabled); NeoForgeClientNetwork.setPowerEnabled(enabled); }
    public static void togglePower() {
        boolean enabled = !powerEnabled();
        setPowerEnabled(enabled);
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            client.player.sendOverlayMessage(Component.translatable(
                    enabled ? "mode.universalutilitybelt.enabled" : "mode.universalutilitybelt.disabled"));
        }
    }


    private static void onMouseButtonPre(InputEvent.MouseButton.Pre event) {
        Minecraft client = Minecraft.getInstance();
        if (event.getAction() == InputConstants.RELEASE) {
            InputConstants.Key useKey = client.options.keyUse.getKey();
            if (useKey.getType() == InputConstants.Type.MOUSE && useKey.getValue() == event.getButton())
                PlacementLatch.placed = false;
            return;
        }
        if (event.getAction() != InputConstants.PRESS) return;
        if (client.player == null || client.gui.screen() != null) return;
        // Match the user's configured Pick Block binding; do not hijack a
        // middle mouse click when Pick Block has been remapped elsewhere.
        InputConstants.Key pickKey = client.options.keyPickItem.getKey();
        if (pickKey.getType() != InputConstants.Type.MOUSE
                || pickKey.getValue() != event.getButton()) return;
        // Only a held borrowed tool needs recovering; otherwise vanilla keeps this click.
        var data = client.player.getMainHandItem().get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (data == null || data.copyTag().getString("universalutilitybelt_borrowed_id").orElse("").isEmpty()) return;
        event.setCanceled(true);
        NeoForgeClientNetwork.recoverCachedBeforePickBlock();
    }

    private static void onAttackInput(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || client.player.isSpectator()) return;

        // This event is the actual client attack input, not merely a crosshair poll.
        if (client.hitResult instanceof EntityHitResult) CombatProtectionHandler.recordAttack();

        if (!NeoForgeClientConfig.protectGrowingCrops()) return;
        if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        if (isImmatureCrop(client.level.getBlockState(hit.getBlockPos()))) event.setCanceled(true);
    }

    private static boolean isImmatureCrop(BlockState state) {
        if (!state.is(BlockTags.CROPS)) return false;
        for (var property : state.getProperties()) {
            if (property instanceof IntegerProperty age && "age".equals(age.getName())) {
                int currentAge = state.getValue(age);
                int maxAge = age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(currentAge);
                return currentAge < maxAge;
            }
        }
        return false;
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("universalutilitybelt", "controls"));
        OPEN_BELT = new KeyMapping("key.universalutilitybelt.open_belt", InputConstants.KEY_B, category);
        DEPOSIT_HELD = new KeyMapping("key.universalutilitybelt.deposit_held", InputConstants.KEY_G, category);
        RADIAL_MENU = new KeyMapping("key.universalutilitybelt.radial_menu", InputConstants.KEY_R, category);
        TOGGLE_POWER = new KeyMapping("key.universalutilitybelt.toggle_enabled", InputConstants.KEY_H, category);
        RECOVER_BORROWED = new KeyMapping("key.universalutilitybelt.recover_cached", InputConstants.KEY_V, category);
        OPEN_SETTINGS = new KeyMapping("key.universalutilitybelt.open_settings", InputConstants.KEY_K, category);
        OPEN_DEBUG = new KeyMapping("key.universalutilitybelt.debug_window", InputConstants.KEY_F8, category);
        TOGGLE_SCREEN_TRACE = new KeyMapping("key.universalutilitybelt.visual_debug", InputConstants.KEY_F7, category);
        event.register(OPEN_BELT);
        event.register(DEPOSIT_HELD);
        event.register(RADIAL_MENU);
        event.register(TOGGLE_POWER);
        event.register(RECOVER_BORROWED);
        event.register(OPEN_SETTINGS);
        event.register(OPEN_DEBUG);
        event.register(TOGGLE_SCREEN_TRACE);
    }
}
