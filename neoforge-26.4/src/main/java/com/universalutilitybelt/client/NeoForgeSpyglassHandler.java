package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeBeltMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.HitResult;

/** Automatic belt spyglass activation while right-click is held at open sky. */
public final class NeoForgeSpyglassHandler {
    private static final int DEFAULT_DELAY_TICKS = 8;
    private static int holdTicks;
    private static int pendingSlot = -1;
    private static boolean useStarted;
    private static int pendingWaitTicks;

    private NeoForgeSpyglassHandler() {}

    public static void tick(Minecraft client) {
        if (client.player == null || client.level == null || client.gameMode == null) {
            reset();
            return;
        }

        boolean useHeld = client.options.keyUse.isDown();
        ItemStack mainHand = client.player.getMainHandItem();

        if (!NeoForgeClientEvents.powerEnabled()) {
            if (client.player.isUsingItem() && mainHand.is(Items.SPYGLASS)) {
                useStarted = true;
                holdTicks = 0;
                return;
            }
            returnIfSafe(mainHand);
            holdTicks = 0;
            return;
        }

        if (pendingSlot >= 0) {
            if (mainHand.is(Items.SPYGLASS) && client.player.isUsingItem()) {
                useStarted = true;
                return;
            }
            if (!useHeld && !client.player.isUsingItem()) {
                returnIfSafe(mainHand);
                return;
            }
            if (!mainHand.is(Items.SPYGLASS)) {
                if (++pendingWaitTicks > 20) {
                    pendingSlot = -1;
                    useStarted = false;
                    pendingWaitTicks = 0;
                }
                return;
            }
            pendingWaitTicks = 0;
        }

        if (!useHeld) {
            holdTicks = 0;
            if (pendingSlot >= 0 && !client.player.isUsingItem()) returnIfSafe(mainHand);
            return;
        }

        if (client.player.isUsingItem() || client.options.keyAttack.isDown()
                || isProjectile(mainHand) || client.hitResult == null
                || client.hitResult.getType() != HitResult.Type.MISS) {
            holdTicks = 0;
            return;
        }

        if (pendingSlot >= 0) {
            if (mainHand.is(Items.SPYGLASS) && !client.player.isUsingItem() && !useStarted) {
                useStarted = client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND).consumesAction();
            }
            return;
        }

        if (++holdTicks < DEFAULT_DELAY_TICKS) return;
        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(
                NeoForgeBeltMenu.findBeltStack(client.player));
        for (int slot = 0; slot < belt.getContainerSize(); slot++) {
            if (belt.getItem(slot).is(Items.SPYGLASS)) {
                pendingSlot = slot;
                pendingWaitTicks = 0;
                useStarted = false;
                NeoForgeClientNetwork.toggleBeltSlot(slot, false);
                return;
            }
        }
    }

    private static boolean isProjectile(ItemStack stack) {
        return stack.is(Items.EGG) || stack.is(Items.SNOWBALL) || stack.is(Items.ENDER_PEARL)
                || stack.is(Items.EXPERIENCE_BOTTLE) || stack.is(Items.SPLASH_POTION)
                || stack.is(Items.LINGERING_POTION);
    }

    private static void returnIfSafe(ItemStack mainHand) {
        if (pendingSlot >= 0) {
            NeoForgeClientNetwork.toggleBeltSlot(pendingSlot, false);
            pendingSlot = -1;
            pendingWaitTicks = 0;
            useStarted = false;
            holdTicks = 0;
        }
    }

    private static void reset() {
        holdTicks = 0;
        pendingSlot = -1;
        useStarted = false;
        pendingWaitTicks = 0;
    }
}
