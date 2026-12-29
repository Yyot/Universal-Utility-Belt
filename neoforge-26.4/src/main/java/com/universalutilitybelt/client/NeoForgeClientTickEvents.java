package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeBeltMenu;
import com.universalutilitybelt.NeoForgeBeltInventory;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class NeoForgeClientTickEvents {
    private static int lastSelectedSlot = -1;
    private static boolean settingsSynced;

    private NeoForgeClientTickEvents() {}

    public static void clientTick(ClientTickEvent.Post event) {
        NeoForgeInventoryDebugTracker.tick(Minecraft.getInstance());
        if (Minecraft.getInstance().player == null) {
            lastSelectedSlot = -1;
            settingsSynced = false;
            return;
        }

        if (!settingsSynced) {
            NeoForgeClientNetwork.setPowerEnabled(NeoForgeClientConfig.beltEnabled());
            NeoForgeClientNetwork.setUseOptions(NeoForgeClientConfig.beltToolUse(), NeoForgeClientConfig.spyglass(), NeoForgeClientConfig.dirtRightClickShovel());
            NeoForgeClientNetwork.setPermanentToolSlot(NeoForgeClientConfig.permanentToolSlotEnabled(), NeoForgeClientConfig.permanentToolSlot());
            for (int i = 0; i < 9; i++) NeoForgeClientNetwork.setAutoReturn(i, NeoForgeClientConfig.autoReturn(i));
            settingsSynced = true;
        }
        if (NeoForgeClientEvents.toggleScreenTraceKeyDown()) {
            boolean enabled = !NeoForgeClientConfig.visualScreenTracking();
            NeoForgeClientConfig.setVisualScreenTracking(enabled);
            NeoForgeScreenVisualDebugTracker.reset();
            com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                    com.universalutilitybelt.NeoForgeBeltDebugLog.Level.INFO, "ScreenTrace",
                    enabled ? "Inventory screen visual tracing enabled (F7 toggles)." : "Inventory screen visual tracing disabled.");
        }
        int selected = Minecraft.getInstance().player.getInventory().getSelectedSlot();
        if (lastSelectedSlot != -1 && selected != lastSelectedSlot) {
            // Treat a manual hotbar-focus change as the end of the current auto-tool selection.
            NeoForgeAutoToolHandler.onHotbarFocusChanged(Minecraft.getInstance());
            if (NeoForgeClientEvents.powerEnabled()
                    && !(NeoForgeClientConfig.permanentToolSlotEnabled() && selected == NeoForgeClientConfig.permanentToolSlot())) {
                NeoForgeClientNetwork.returnBorrowed();
            }
        }
        lastSelectedSlot = selected;

        if (NeoForgeClientEvents.openUpdaterKeyDown()) { NeoForgeClientEvents.openUpdater(); return; }
        if (NeoForgeClientEvents.openDebugKeyDown()) {
            Minecraft client = Minecraft.getInstance();
            if (client.gui.screen() instanceof NeoForgeBeltDebugScreen debug) {
                client.gui.setScreen(debug.parent());
            } else {
                client.gui.setScreen(new NeoForgeBeltDebugScreen(client.gui.screen()));
            }
            return;
        }
        if (NeoForgeClientEvents.togglePowerKeyDown()) NeoForgeClientEvents.togglePower();
        if (NeoForgeClientEvents.openSettingsKeyDown()) {
            NeoForgeClientEvents.openSettings();
            return;
        }
        if (NeoForgeClientEvents.recoverBorrowedKeyDown() || NeoForgeClientEvents.returnBorrowedToolKeyDown()) NeoForgeClientNetwork.forceReturnBorrowed();
        if (NeoForgeClientEvents.openBeltKeyDown()) NeoForgeClientNetwork.openBelt();
        if (NeoForgeClientEvents.depositHeldKeyDown()) NeoForgeClientNetwork.depositHeld();
        if (NeoForgeClientEvents.radialMenuKeyDown()) {
            ItemStack beltStack = NeoForgeBeltMenu.findBeltStack(Minecraft.getInstance().player);
            if (!beltStack.isEmpty()) {
                Minecraft.getInstance().gui.setScreen(new NeoForgeRadialScreen(new NeoForgeBeltInventory(beltStack)));
            }
        }
        NeoForgeBeltToolUseHandler.tick(Minecraft.getInstance());
        NeoForgeSpyglassHandler.tick(Minecraft.getInstance());
        NeoForgeAutoToolHandler.tick(Minecraft.getInstance());
    }
}
