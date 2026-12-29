package com.universalutilitybelt.client;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Protects a held combat weapon from automatic mining-tool selection. */
public final class CombatProtectionHandler {
    private static final int COMBAT_GRACE_TICKS = 15;
    private static UUID trackedPlayer;
    private static int protectionTicks;
    private static BlockPos miningIntentTarget;
    private static int miningIntentTicks;
    private static final int MINING_INTENT_CONFIRM_TICKS = 3;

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

        // A deliberate, sustained block-mining input takes priority over the
        // combat grace period. Require the same block to remain targeted while
        // attack is held for three consecutive client ticks; simply looking at
        // a block or briefly clicking it cannot pull out a mining tool.
        boolean miningSameBlock = false;
        if (client.options.keyAttack.isDown()
                && client.hitResult instanceof BlockHitResult blockHit
                && blockHit.getType() == HitResult.Type.BLOCK) {
            BlockPos target = blockHit.getBlockPos();
            if (target.equals(miningIntentTarget)) {
                miningIntentTicks++;
            } else {
                miningIntentTarget = target.immutable();
                miningIntentTicks = 1;
            }
            miningSameBlock = miningIntentTicks >= MINING_INTENT_CONFIRM_TICKS;
        } else {
            miningIntentTarget = null;
            miningIntentTicks = 0;
        }

        if (miningSameBlock) {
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
        miningIntentTarget = null;
        miningIntentTicks = 0;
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
