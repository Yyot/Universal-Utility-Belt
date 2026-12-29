package com.universalutilitybelt.client;

import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Temporarily protects the weapon in the main hand from automatic mining-tool
 * selection while the player is fighting or actively using a ranged weapon.
 */
public final class CombatProtectionHandler {
    private static final int COMBAT_GRACE_TICKS = 15;
    private static UUID trackedPlayer;
    private static int protectionTicks;

    private CombatProtectionHandler() {}

    /**
     * Returns true while automatic tool selection should leave the held weapon
     * alone. Entity attacks refresh the grace period, so brief crosshair movement
     * onto the ground cannot pull a mining tool out between rapid attacks.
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

    /** Clears transient combat state when the client changes player/world or disables the belt. */
    public static void reset() {
        trackedPlayer = null;
        protectionTicks = 0;
    }

    private static boolean isCombatWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;

        // Tags cover vanilla and modded swords/axes; explicit items cover the
        // other standard weapon families whose use animations signal combat.
        return stack.is(ItemTags.SWORDS)
                || stack.is(ItemTags.AXES)
                || stack.is(Items.BOW)
                || stack.is(Items.CROSSBOW)
                || stack.is(Items.TRIDENT)
                || stack.is(Items.MACE);
    }
}
