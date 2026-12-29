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

/** Protects the player's combat choice from automatic mining-tool selection. */
public final class CombatProtectionHandler {
    private static final int COMBAT_GRACE_TICKS = 30;
    private static final int MINING_INTENT_CONFIRM_TICKS = 3;
    private static UUID trackedPlayer;
    private static int protectionTicks;
    private static boolean lockLogged;
    private static BlockPos miningIntentTarget;
    private static int miningIntentTicks;

    private CombatProtectionHandler() {}

    /** Called by loader attack callbacks when an entity attack is actually issued. */
    public static void recordAttack() {
        protectionTicks = COMBAT_GRACE_TICKS;
        if (!lockLogged) {
            NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.INFO, "Combat",
                    "COMBAT_ATTACK_DETECTED; automatic tool selection locked for " + COMBAT_GRACE_TICKS + " ticks.");
            lockLogged = true;
        }
    }

    /** Returns true while automatic tool changes must be suppressed, regardless of held stack. */
    public static boolean shouldProtectHeldItem(Minecraft client) {
        if (client == null || client.player == null) {
            reset();
            return false;
        }
        UUID playerId = client.player.getUUID();
        if (!playerId.equals(trackedPlayer)) {
            trackedPlayer = playerId;
            protectionTicks = 0;
            lockLogged = false;
            miningIntentTarget = null;
            miningIntentTicks = 0;
        }

        boolean miningSameBlock = false;
        if (client.options.keyAttack.isDown()
                && client.hitResult instanceof BlockHitResult blockHit
                && blockHit.getType() == HitResult.Type.BLOCK) {
            BlockPos target = blockHit.getBlockPos();
            if (target.equals(miningIntentTarget)) miningIntentTicks++;
            else {
                miningIntentTarget = target.immutable();
                miningIntentTicks = 1;
            }
            miningSameBlock = miningIntentTicks >= MINING_INTENT_CONFIRM_TICKS;
        } else {
            miningIntentTarget = null;
            miningIntentTicks = 0;
        }

        if (miningSameBlock) {
            if (protectionTicks > 0) {
                NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.INFO, "Combat",
                        "MINING_OVERRIDE target=" + miningIntentTarget.toShortString()
                                + "; combat lock cleared after sustained block attack input.");
            }
            protectionTicks = 0;
            lockLogged = false;
            return false;
        }

        // Fallback for attacks not captured by a loader callback. This only refreshes
        // while the attack key is directed at an entity; the callback handles the hit itself.
        boolean attackingEntity = client.options.keyAttack.isDown()
                && client.hitResult instanceof EntityHitResult;
        if (attackingEntity) recordAttack();

        if (protectionTicks > 0) {
            protectionTicks--;
            if (protectionTicks == 0) {
                lockLogged = false;
                NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.INFO, "Combat",
                        "COMBAT_LOCK_EXPIRED; automatic mining-tool selection may resume.");
            }
        }
        return protectionTicks > 0;
    }

    /** A deliberate hotbar change is an explicit manual override. */
    public static void manualOverride() {
        if (protectionTicks > 0) {
            NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.INFO, "Combat",
                    "COMBAT_LOCK_MANUAL_OVERRIDE; player changed hotbar selection.");
        }
        protectionTicks = 0;
        lockLogged = false;
        miningIntentTarget = null;
        miningIntentTicks = 0;
    }

    public static void reset() {
        trackedPlayer = null;
        protectionTicks = 0;
        lockLogged = false;
        miningIntentTarget = null;
        miningIntentTicks = 0;
    }

    private static boolean isCombatWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES)
                || stack.is(Items.BOW) || stack.is(Items.CROSSBOW)
                || stack.is(Items.TRIDENT) || stack.is(Items.MACE);
    }
}
