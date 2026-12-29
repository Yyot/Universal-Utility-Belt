package com.universalutilitybelt.client;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;

/** Protects a held combat weapon from automatic mining-tool selection. */
public final class CombatProtectionHandler {
    private static final int COMBAT_GRACE_TICKS = 15;
    private static UUID trackedPlayer;
    private static int protectionTicks;

    private CombatProtectionHandler() {}

    /**
     * Entity attacks and active weapon use refresh a short grace period. This
     * prevents crosshair movement onto nearby blocks from replacing a weapon
     * between repeated attacks or immediately after drawing/firing a projectile.
     */
    public static boolean shouldProtectHeldItem(Minecraft client) {
        if (client == null || client.player == null) {
            reset();
            return false;
        }

        UUID playerId = client.player.getUUID();
        if (!playerId.equals(trackedPlayer)) {
            trackedPlayer = playerId;
            protectionTicks = 0;
        }

        ItemStack held = client.player.getMainHandItem();
        if (!isCombatWeapon(held)) {
            protectionTicks = 0;
            return false;
        }

        boolean attackingEntity = client.options.keyAttack.isDown()
                && client.hitResult instanceof EntityHitResult;
        boolean usingWeapon = client.player.isUsingItem();

        if (attackingEntity || usingWeapon) {
            protectionTicks = COMBAT_GRACE_TICKS;
        } else if (protectionTicks > 0) {
            protectionTicks--;
        }
        return protectionTicks > 0;
    }

    public static void reset() {
        trackedPlayer = null;
        protectionTicks = 0;
    }

    private static boolean isCombatWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return stack.is(ItemTags.SWORDS)
                || stack.is(ItemTags.AXES)
                || stack.is(Items.BOW)
                || stack.is(Items.CROSSBOW)
                || stack.is(Items.TRIDENT)
                || stack.is(Items.MACE);
    }
}
