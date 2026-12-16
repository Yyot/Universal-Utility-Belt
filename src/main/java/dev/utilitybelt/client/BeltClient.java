package dev.utilitybelt.client;

import dev.utilitybelt.UniversalUtilityBelt;
import dev.utilitybelt.storage.BeltContents;
import dev.utilitybelt.tools.UtilityItemRules;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.state.BlockState;
import org.lwjgl.glfw.GLFW;

public final class BeltClient implements ClientModInitializer {
    private static KeyMapping openKey;
    private static KeyMapping radialKey;
    private static KeyMapping modeKey;
    private static KeyMapping toggleKey;

    public static boolean enabled = true;
    public static Mode mode = Mode.AUTOMATIC;
    private static int manualSelection = 0;

    public enum Mode { AUTOMATIC, MANUAL, PASSIVE }

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                UniversalUtilityBelt.id("controls"));

        openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.universal_utility_belt.open", GLFW.GLFW_KEY_G, category));
        radialKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.universal_utility_belt.radial", GLFW.GLFW_KEY_R, category));
        modeKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.universal_utility_belt.mode", GLFW.GLFW_KEY_V, category));
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.universal_utility_belt.toggle", GLFW.GLFW_KEY_H, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            while (openKey.consumeClick()) openBeltScreen();
            while (radialKey.consumeClick()) openRadialScreen();
            while (modeKey.consumeClick()) {
                mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length];
                client.player.displayClientMessage(Component.literal("Utility Belt: " + mode), true);
            }
            while (toggleKey.consumeClick()) {
                enabled = !enabled;
                client.player.displayClientMessage(Component.literal("Utility Belt " +
                        (enabled ? "enabled" : "disabled")), true);
            }
        });
    }

    public static void openBeltScreen() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ItemStack belt = findEquippedBelt(mc.player);
        if (belt.isEmpty()) {
            mc.player.displayClientMessage(Component.literal("Equip your Utility Belt in the legs/belt slot first."), true);
            return;
        }
        mc.setScreenAndShow(new BeltScreen(belt));
    }

    public static void openRadialScreen() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ItemStack belt = findEquippedBelt(mc.player);
        if (belt.isEmpty()) {
            mc.player.displayClientMessage(Component.literal("No Utility Belt equipped."), true);
            return;
        }
        mc.setScreenAndShow(new RadialScreen(belt));
    }

    public static ItemStack findEquippedBelt(LocalPlayer player) {
        try {
            var component = dev.emi.trinkets.api.TrinketsApi.getTrinketComponent(player);
            if (component.isEmpty()) return ItemStack.EMPTY;
            var groups = component.get().getInventory();
            var legs = groups.get("legs");
            if (legs == null) return ItemStack.EMPTY;
            var belt = legs.get("belt");
            if (belt == null || belt.getContainerSize() == 0) return ItemStack.EMPTY;
            ItemStack stack = belt.getStack(0);
            return stack.is(dev.utilitybelt.UniversalUtilityBelt.UTILITY_BELT) ? stack : ItemStack.EMPTY;
        } catch (Throwable ignored) {
            return ItemStack.EMPTY;
        }
    }
}
