package com.universalutilitybelt.client;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Protects the player's combat choice from automatic mining-tool selection. */
public final class CombatProtectionHandler {
    private static final int MINING_INTENT_CONFIRM_TICKS = 3;
    private static UUID trackedPlayer;
    private static int protectionTicks;
    private static boolean lockLogged;
    private static BlockPos miningIntentTarget;
    private static int miningIntentTicks;

    private CombatProtectionHandler() {}

    /** Called by loader attack callbacks when an entity attack is actually issued. */
    public static void recordAttack() {
        CombatSettings.load();
        protectionTicks = CombatSettings.lockTicks;
        if (!lockLogged) {
            NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.INFO, "Combat",
                    "COMBAT_ATTACK_DETECTED; automatic tool selection locked for " + CombatSettings.lockTicks + " ticks.");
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

        CombatSettings.load();
        if (!CombatSettings.protection) {
            protectionTicks = 0;
            lockLogged = false;
            return false;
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
            boolean guarded = protectionTicks > 0 || isCombatWeapon(client.player.getMainHandItem());
            miningSameBlock = miningIntentTicks >= (guarded ? CombatSettings.holdTicks : MINING_INTENT_CONFIRM_TICKS);
        } else {
            miningIntentTarget = null;
            miningIntentTicks = 0;
        }

        // Sneaking while mining is a deliberate request for the tool.
        boolean forced = CombatSettings.sneakOverride && miningIntentTarget != null
                && client.options.keyShift.isDown();

        // With a weapon out, a click on a block is treated as a missed swing
        // while a hostile mob is close, or until the block has been held.
        if (!forced && miningIntentTarget != null && isCombatWeapon(client.player.getMainHandItem())
                && (!miningSameBlock || CombatSettings.threatCheck && hostileNearby(client))) {
            if (protectionTicks > 0) protectionTicks--;
            return true;
        }

        if (forced || miningSameBlock) {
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

    private static boolean hostileNearby(Minecraft client) {
        if (client.level == null) return false;
        return !client.level.getEntitiesOfClass(Mob.class,
                client.player.getBoundingBox().inflate(CombatSettings.threatRadius),
                mob -> mob instanceof Enemy && (!(mob instanceof NeutralMob) || mob.isAggressive())
                        && mob.isAlive() && client.player.hasLineOfSight(mob)).isEmpty();
    }

    // Axes are left out because they are also mining tools; a hit still starts the combat lock.
    private static boolean isCombatWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return stack.is(ItemTags.SWORDS)
                || stack.is(Items.BOW) || stack.is(Items.CROSSBOW)
                || stack.is(Items.TRIDENT) || stack.is(Items.MACE);
    }
}
