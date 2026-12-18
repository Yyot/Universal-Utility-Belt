package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeBeltMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.HitResult;

/** Automatic spyglass selection with the same hold and projectile quiet periods as Fabric. */
public final class NeoForgeSpyglassHandler {
    private static int holdTicks;
    private static int pendingSlot = -1;
    private static boolean useStarted;
    private static int pendingWaitTicks;
    private static Item lastProjectileItem;
    private static int lastProjectileCount = -1;
    private static int projectileQuietTicks;
    private static boolean projectileWasConsumed;
    private static final int MIN_PROJECTILE_QUIET_TICKS = 20;

    private NeoForgeSpyglassHandler() {}

    public static void tick(Minecraft client) {
        if (client.player == null || client.level == null || client.gameMode == null) {
            reset();
            return;
        }

        boolean useHeld = client.options.keyUse.isDown();
        ItemStack mainHand = client.player.getMainHandItem();

        if (!NeoForgeClientEvents.powerEnabled() || !NeoForgeClientConfig.spyglass()) {
            clearProjectileState();
            holdTicks = 0;
            if (pendingSlot >= 0) {
                if (client.player.isUsingItem() && mainHand.is(Items.SPYGLASS)) {
                    useStarted = true;
                    return;
                }
                if (mainHand.is(Items.SPYGLASS)) NeoForgeClientNetwork.toggleBeltSlot(pendingSlot, false);
                clearPending();
            }
            return;
        }

        if (!useHeld) {
            clearProjectileState();
            holdTicks = 0;
            if (pendingSlot >= 0) {
                if (client.player.isUsingItem() && mainHand.is(Items.SPYGLASS)) {
                    useStarted = true;
                    return;
                }
                if (mainHand.is(Items.SPYGLASS)) NeoForgeClientNetwork.toggleBeltSlot(pendingSlot, false);
                clearPending();
            }
            return;
        }

        boolean holdingProjectile = isProjectile(mainHand);
        if (holdingProjectile) {
            Item projectileItem = mainHand.getItem();
            int projectileCount = mainHand.getCount();
            if (projectileItem != lastProjectileItem) {
                lastProjectileItem = projectileItem;
                lastProjectileCount = projectileCount;
                projectileQuietTicks = 0;
                projectileWasConsumed = false;
            } else if (projectileCount != lastProjectileCount) {
                lastProjectileCount = projectileCount;
                projectileQuietTicks = 0;
                projectileWasConsumed = true;
            }
        } else if (lastProjectileItem != null && lastProjectileCount > 0) {
            projectileWasConsumed = true;
        }

        if (client.hitResult == null || client.hitResult.getType() != HitResult.Type.MISS) {
            holdTicks = 0;
            return;
        }

        if (holdingProjectile || lastProjectileItem != null) {
            if (!projectileWasConsumed) {
                holdTicks = 0;
                return;
            }
            projectileQuietTicks++;
            int threshold = Math.max(NeoForgeClientConfig.spyglassDelayTicks(), MIN_PROJECTILE_QUIET_TICKS);
            if (projectileQuietTicks < threshold) {
                holdTicks = 0;
                return;
            }
            holdTicks = NeoForgeClientConfig.spyglassDelayTicks();
            clearProjectileState();
        }

        if ((client.player.isUsingItem() && !mainHand.is(Items.SPYGLASS))
                || client.options.keyAttack.isDown() || NeoForgeAutoToolHandler.isSelectionPending()) {
            holdTicks = 0;
            return;
        }

        if (pendingSlot >= 0) {
            if (mainHand.is(Items.SPYGLASS)) {
                if (client.player.isUsingItem() || useHeld) useStarted = true;
                if (!useHeld && !client.player.isUsingItem()) returnIfSafe(mainHand);
                return;
            }
            if (!useHeld && !client.player.isUsingItem()) {
                returnIfSafe(mainHand);
                return;
            }
            if (++pendingWaitTicks > 20) clearPending();
            return;
        }

        holdTicks++;
        if (holdTicks < NeoForgeClientConfig.spyglassDelayTicks()) return;

        if (client.player.isUsingItem() && mainHand.is(Items.SPYGLASS)) {
            useStarted = true;
            return;
        }

        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(NeoForgeBeltMenu.findBeltStack(client.player));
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
        if (pendingSlot >= 0 && mainHand.is(Items.SPYGLASS)) {
            NeoForgeClientNetwork.toggleBeltSlot(pendingSlot, false);
            clearPending();
            holdTicks = 0;
        }
    }

    private static void clearPending() {
        pendingSlot = -1;
        pendingWaitTicks = 0;
        useStarted = false;
    }

    private static void clearProjectileState() {
        lastProjectileItem = null;
        lastProjectileCount = -1;
        projectileQuietTicks = 0;
        projectileWasConsumed = false;
    }

    private static void reset() {
        holdTicks = 0;
        clearPending();
        clearProjectileState();
    }
}
