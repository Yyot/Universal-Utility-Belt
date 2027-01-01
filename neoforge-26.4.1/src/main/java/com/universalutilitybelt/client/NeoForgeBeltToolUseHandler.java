package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeBeltMenu;
import com.universalutilitybelt.NeoForgeContent;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Borrows a belt tool and replays the original right-click once the server swap arrives. */
public final class NeoForgeBeltToolUseHandler {
    private static int pendingSlot = -1;
    private static Item pendingExpectedItem;
    private static int pendingTicks;
    private static boolean interactionSent;
    private static net.minecraft.core.BlockPos lastIgnoredRightClickTarget;
    private static boolean lastNativeRightClickLogged;

    /** Called before vanilla placement, while the held BlockItem is still identifiable. */
    /** Preserve native non-BlockItem right-click actions until the use button is released. */
    public static void markNativeRightClickAttempt(ItemStack stack) {
        if (hasNativeRightClickAction(stack)
                && !shouldUseBeltHoeForHeldCrop(Minecraft.getInstance(), stack, true)) {
            PlacementLatch.placed = true;
            reset();
        }
    }

    public static void markBlockPlacementAttempt() {
        reset();
    }

    private NeoForgeBeltToolUseHandler() {}

    public static boolean isPending() { return pendingSlot >= 0; }

    public static void tick(Minecraft client) {
        if (client.player == null || client.level == null || client.gameMode == null
                || !NeoForgeClientEvents.powerEnabled()) {
            reset();
            return;
        }

        boolean held = client.options.keyUse.isDown();
        if (PlacementLatch.placed) {
            reset();
            return;
        }
        ItemStack hand = client.player.getMainHandItem();

        // Opening a container is a block interaction, not a request to borrow its mining tool.
        // Chests are axe-mineable; do not pull an axe from the belt just to open one.
        if (!held) { lastIgnoredRightClickTarget = null; lastNativeRightClickLogged = false; }
        if (isMenuProviderBlockTarget(client) || isToggleInteractionBlockTarget(client)) {
            if (held && client.hitResult instanceof BlockHitResult hit
                    && hit.getType() == HitResult.Type.BLOCK) {
                net.minecraft.core.BlockPos target = hit.getBlockPos();
                if (!target.equals(lastIgnoredRightClickTarget)) {
                    BlockState targetState = client.level.getBlockState(target);
                    com.universalutilitybelt.NeoForgeBeltDebugLog.add(com.universalutilitybelt.NeoForgeBeltDebugLog.Level.INFO, "ToolUse",
                            "RIGHT_CLICK_TARGET block=" + targetState.getBlock().getDescriptionId()
                                    + " pos=" + target + " decision=VANILLA_PASSTHROUGH reason=interactive_block");
                }
                lastIgnoredRightClickTarget = target.immutable();
            }
            reset();
            return;
        }

        boolean usingItem = client.player.isUsingItem();
        boolean nativeRightClickAction = hasNativeRightClickAction(hand)
                && !shouldUseBeltHoeForHeldCrop(client, hand, held);
        if (usingItem || nativeRightClickAction) {
            if (held && !usingItem && nativeRightClickAction && !lastNativeRightClickLogged) {
                com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                        com.universalutilitybelt.NeoForgeBeltDebugLog.Level.INFO, "ToolUse",
                        "NATIVE_HANDLER decision=VANILLA_PASSTHROUGH reason=native_item_action item="
                                + hand.getHoverName().getString());
                lastNativeRightClickLogged = true;
            }
            reset();
            return;
        }

        if (held && client.hitResult instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK
                && shouldPreserveHeldBlockItem(client, hit, hand)) {
            // While a BlockItem remains in hand, let vanilla own the click. If a
            // successful placement consumes it, PlacementLatch protects this press.
            reset();
            return;
        }

if (pendingSlot >= 0) {
            if (++pendingTicks > 20) {
                reset();
                return;
            }
            if (pendingExpectedItem != null && client.player.getMainHandItem().is(pendingExpectedItem)
                    && !interactionSent) {
                if (client.hitResult instanceof BlockHitResult blockHit
                        && blockHit.getType() == HitResult.Type.BLOCK) {
                    client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, blockHit);
                    interactionSent = true;
                } else if (client.hitResult instanceof EntityHitResult entityHit) {
                    client.gameMode.interact(client.player, entityHit.getEntity(), entityHit, InteractionHand.MAIN_HAND);
                    interactionSent = true;
                }
                if (interactionSent) reset();
            }
            return;
        }

        if (!held || !NeoForgeClientConfig.beltToolUse()) return;

        if (isCurrentHandToolForTarget(client)) return;
        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(NeoForgeBeltMenu.findBeltStack(client.player));
        int slot = findRightClickTool(belt, client);
        if (slot < 0) return;

        pendingSlot = slot;
        pendingExpectedItem = belt.getItem(slot).getItem();
        pendingTicks = 0;
        interactionSent = false;
        // Right-click tool use is a manual loan, not automatic mining selection.
        // Keep it in the selected slot and let the pouch's Auto Return setting apply.
        NeoForgeClientNetwork.toggleBeltSlot(slot, false);
    }

    /** True when right-clicking this block opens or is handled by a container/menu. */
    private static boolean isMenuProviderBlockTarget(Minecraft client) {
        if (client.level == null || !(client.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return false;
        var pos = hit.getBlockPos();
        return client.level.getBlockEntity(pos) instanceof net.minecraft.world.MenuProvider
                || client.level.getBlockState(pos).getBlock() instanceof net.minecraft.world.MenuProvider;
    }

    /** Doors, trapdoors, gates, buttons, and levers are right-click actions, not mining targets. */
    private static boolean isToggleInteractionBlockTarget(Minecraft client) {
        if (client.level == null || !(client.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return false;
        net.minecraft.world.level.block.Block block = client.level.getBlockState(hit.getBlockPos()).getBlock();
        return block instanceof net.minecraft.world.level.block.DoorBlock
                || block instanceof net.minecraft.world.level.block.TrapDoorBlock
                || block instanceof net.minecraft.world.level.block.FenceGateBlock
                || block instanceof net.minecraft.world.level.block.ButtonBlock
                || block instanceof net.minecraft.world.level.block.LeverBlock;
    }

    private static boolean shouldUseBeltHoeForHeldCrop(Minecraft client, ItemStack stack, boolean useHeld) {
        if (!useHeld || stack.isEmpty() || NeoForgeClientConfig.dirtRightClickShovel()
                || !(stack.is(Items.CARROT) || stack.is(Items.POTATO))
                || !(client.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return false;
        return isHoeTarget(client.level.getBlockState(hit.getBlockPos()), client, hit);
    }

    private static boolean hasNativeRightClickAction(ItemStack stack) {
        return !stack.isEmpty() && (stack.getUseAnimation() != ItemUseAnimation.NONE
                || stack.getItem() instanceof BucketItem || stack.is(Items.MILK_BUCKET)
                || stack.is(Items.POWDER_SNOW_BUCKET) || stack.is(Items.EGG) || stack.is(Items.SNOWBALL)
                || stack.is(Items.ENDER_PEARL) || stack.is(Items.EXPERIENCE_BOTTLE)
                || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION)
                || stack.getItem() instanceof net.minecraft.world.item.BoatItem
                || stack.getItem() instanceof net.minecraft.world.item.MinecartItem
                || stack.getItem() instanceof net.minecraft.world.item.SpawnEggItem
                || stack.getItem() instanceof net.minecraft.world.item.ArmorStandItem
                || stack.getItem() instanceof net.minecraft.world.item.EndCrystalItem
                || stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE)
                || stack.is(Items.FIREWORK_ROCKET) || stack.is(Items.BONE_MEAL)
                || stack.is(Items.ENDER_EYE) || stack.is(Items.PAINTING)
                || stack.is(Items.ITEM_FRAME) || stack.is(Items.GLOW_ITEM_FRAME)
                || stack.is(Items.SHEARS));
    }

    private static boolean shouldPreserveHeldBlockItem(Minecraft client, BlockHitResult hit, ItemStack held) {
        // A held BlockItem owns right-click while the player is attempting to
        // place blocks. Do not let simulated placement checks allow belt tools
        // to steal the click when vanilla's actual placement path differs.
        // Carrots and potatoes intentionally yield to the belt hoe on a valid tilling target.
        if (shouldUseBeltHoeForHeldCrop(client, held, true)) return false;
        return held.getItem() instanceof BlockItem;
    }

    private static boolean isCurrentHandToolForTarget(Minecraft client) {
        ItemStack hand = client.player.getMainHandItem();
        if (hand.isEmpty() || client.hitResult == null) return false;
        if (client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockState state = client.level.getBlockState(hit.getBlockPos());
            if (NeoForgeClientConfig.dirtRightClickShovel()) {
                if (isShovelTarget(state, client, hit) && hand.is(ItemTags.SHOVELS)) return true;
            } else if (isHoeTarget(state, client, hit) && hand.is(ItemTags.HOES)) return true;
            if ((state.is(BlockTags.LOGS) || state.is(BlockTags.MINEABLE_WITH_AXE)) && hand.is(ItemTags.AXES)) return true;
            return state.getBlock() instanceof BrushableBlock && hand.is(Items.BRUSH);
        }
        if (client.hitResult instanceof EntityHitResult hit) {
            Entity target = hit.getEntity();
            return isShearableTarget(target) && (hand.is(Items.SHEARS) || client.player.getOffhandItem().is(Items.SHEARS));
        }
        return false;
    }

    private static int findRightClickTool(NeoForgeBeltInventory belt, Minecraft client) {
        if (belt == null || client.hitResult == null) return -1;
        if (client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockState state = client.level.getBlockState(hit.getBlockPos());
            for (int i = 0; i < belt.getContainerSize(); i++) {
                ItemStack tool = belt.getItem(i);
                if (NeoForgeClientConfig.dirtRightClickShovel()) {
                    if (tool.is(ItemTags.SHOVELS) && isShovelTarget(state, client, hit)) return i;
                } else if (tool.is(ItemTags.HOES) && isHoeTarget(state, client, hit)) return i;
                if (tool.is(ItemTags.AXES) && (state.is(BlockTags.LOGS) || state.is(BlockTags.MINEABLE_WITH_AXE))) return i;
                if (tool.is(Items.BRUSH) && state.getBlock() instanceof BrushableBlock) return i;
            }
        }
        if (client.hitResult instanceof EntityHitResult hit && isShearableTarget(hit.getEntity())) {
            for (int i = 0; i < belt.getContainerSize(); i++) if (belt.getItem(i).is(Items.SHEARS)) return i;
        }
        return -1;
    }

    private static boolean isHoeTarget(BlockState state, Minecraft client, BlockHitResult hit) {
        return hit.getDirection() != Direction.DOWN && client.level.getBlockState(hit.getBlockPos().above()).isAir()
                && (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.ROOTED_DIRT));
    }

    private static boolean isShovelTarget(BlockState state, Minecraft client, BlockHitResult hit) {
        return hit.getDirection() != Direction.DOWN && client.level.getBlockState(hit.getBlockPos().above()).isAir()
                && (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM));
    }

    private static boolean isShearableTarget(Entity entity) {
        return entity instanceof Sheep || entity instanceof MushroomCow || entity instanceof SnowGolem;
    }

    public static void reset() {
        pendingSlot = -1;
        pendingExpectedItem = null;
        pendingTicks = 0;
        interactionSent = false;
        lastIgnoredRightClickTarget = null;
        lastNativeRightClickLogged = false;
    }
}
