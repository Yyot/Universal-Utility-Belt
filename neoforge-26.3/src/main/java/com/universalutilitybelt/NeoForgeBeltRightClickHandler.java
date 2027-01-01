package com.universalutilitybelt;

import eu.pb4.trinkets.api.TrinketInventory;
import eu.pb4.trinkets.api.TrinketsApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** NeoForge adapter for the current Fabric right-click tool selection rules. */
public final class NeoForgeBeltRightClickHandler {
    private NeoForgeBeltRightClickHandler() {}

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || event.getHand() != InteractionHand.MAIN_HAND
                || player.isSpectator() || player.isUsingItem()) return;

        BlockHitResult hit = event.getHitVec();
        Level level = event.getLevel();
        BlockState state = level.getBlockState(hit.getBlockPos());
        boolean opensMenu = state.getMenuProvider(level, hit.getBlockPos()) != null;
        if (isVanillaInteractionTarget(state, level, hit)) {
            if (opensMenu) NeoForgeBorrowedToolManager.returnBorrowedOnHotbarFocusChange(player);
            return;
        }
        if (!NeoForgeNetwork.isPowerEnabled(player) || !NeoForgeNetwork.isBeltToolUseEnabled(player)) return;

        ItemStack held = player.getItemInHand(event.getHand());
        if (hasNativeRightClickAction(held)) return;
        if (isRelevantBlockTool(held, state, level, hit, player)) return;
        if (shouldPreserveHeldBlockItem(player, level, hit, held)) return;

        NeoForgeBeltInventory belt = findBelt(player);
        int slot = findBlockTool(belt, state, level, hit, player);
        if (slot < 0) return;

        ItemStack tool = belt.getItem(slot);
        // Hoe actions are replayed client-side after the borrowed hoe reaches the hand.
        if (tool.is(ItemTags.HOES)) return;
        InteractionResult result = tool.useOn(new UseOnContext(level, player, event.getHand(), tool, hit));
        if (result.consumesAction()) {
            belt.setItem(slot, tool.copy());
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }

    public static void onRightClickEntity(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !NeoForgeNetwork.isPowerEnabled(player)
                || !NeoForgeNetwork.isBeltToolUseEnabled(player)
                || event.getHand() != InteractionHand.MAIN_HAND
                || player.isSpectator() || player.isUsingItem()
                || !(event.getTarget() instanceof LivingEntity target)
                || !isShearableTarget(target)) return;

        ItemStack held = player.getItemInHand(event.getHand());
        ItemStack offhand = player.getOffhandItem();
        if (held.is(Items.WHEAT) || held.is(Items.BOWL)
                || offhand.is(Items.WHEAT) || offhand.is(Items.BOWL)) return;
        if (hasNativeRightClickAction(held) || held.is(Items.SHEARS) || offhand.is(Items.SHEARS)) return;

        // Preserve native entity interactions (name tags, dyes, food, leads, etc.)
        // before attempting the belt shears. Because this is a NeoForge event
        // adapter (rather than a Fabric interaction callback), cancel the
        // original interaction when we invoke the held item's action ourselves;
        // otherwise vanilla can invoke the same action a second time.
        if (!held.isEmpty()) {
            InteractionResult heldResult = held.interactLivingEntity(player, target, event.getHand());
            if (heldResult.consumesAction()) {
                event.setCancellationResult(heldResult);
                event.setCanceled(true);
                return;
            }
        }

        NeoForgeBeltInventory belt = findBelt(player);
        int slot = findShears(belt);
        if (slot < 0) return;
        ItemStack shears = belt.getItem(slot);
        InteractionResult result = shears.interactLivingEntity(player, target, event.getHand());
        if (result.consumesAction()) {
            belt.setItem(slot, shears.copy());
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }

    private static NeoForgeBeltInventory findBelt(net.minecraft.world.entity.player.Player player) {
        var attachment = TrinketsApi.getAttachment(player);
        if (attachment != null) {
            TrinketInventory slot = attachment.getInventory("legs/belt");
            if (slot != null && slot.getContainerSize() > 0
                    && slot.getItem(0).getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)
                return new NeoForgeBeltInventory(slot.getItem(0), player);
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)
                return new NeoForgeBeltInventory(stack, player);
        }
        return null;
    }

    /** Keep vanilla-owned interactive blocks and menu-opening blocks out of belt tool use. */
    private static boolean isVanillaInteractionTarget(BlockState state, Level level, BlockHitResult hit) {
        var block = state.getBlock();
        return block instanceof net.minecraft.world.level.block.DoorBlock
                || block instanceof net.minecraft.world.level.block.TrapDoorBlock
                || block instanceof net.minecraft.world.level.block.FenceGateBlock
                || block instanceof net.minecraft.world.level.block.ButtonBlock
                || block instanceof net.minecraft.world.level.block.LeverBlock
                || state.getMenuProvider(level, hit.getBlockPos()) != null;
    }

    private static boolean isRelevantBlockTool(ItemStack stack, BlockState state, Level level,
                                                BlockHitResult hit, ServerPlayer player) {
        if (stack.is(ItemTags.AXES)) return state.is(BlockTags.LOGS) || state.is(BlockTags.MINEABLE_WITH_AXE);
        if (stack.is(Items.BRUSH)) return state.getBlock() instanceof BrushableBlock;
        if (NeoForgeNetwork.useDirtShovel(player))
            return stack.is(ItemTags.SHOVELS) && isShovelTarget(state, level, hit);
        return stack.is(ItemTags.HOES) && isHoeTarget(state, level, hit);
    }

    private static int findBlockTool(NeoForgeBeltInventory belt, BlockState state, Level level,
                                     BlockHitResult hit, ServerPlayer player) {
        if (belt == null) return -1;
        for (int i = 0; i < belt.getContainerSize(); i++) {
            ItemStack tool = belt.getItem(i);
            if (NeoForgeNetwork.useDirtShovel(player)) {
                if (tool.is(ItemTags.SHOVELS) && isShovelTarget(state, level, hit)) return i;
            } else if (tool.is(ItemTags.HOES) && isHoeTarget(state, level, hit)) return i;
            if (tool.is(ItemTags.AXES) && (state.is(BlockTags.LOGS) || state.is(BlockTags.MINEABLE_WITH_AXE))) return i;
            if (tool.is(Items.BRUSH) && state.getBlock() instanceof BrushableBlock) return i;
        }
        return -1;
    }

    private static boolean isHoeTarget(BlockState state, Level level, BlockHitResult hit) {
        return hit.getDirection() != Direction.DOWN && level.getBlockState(hit.getBlockPos().above()).isAir()
                && (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.ROOTED_DIRT));
    }

    private static boolean isShovelTarget(BlockState state, Level level, BlockHitResult hit) {
        return hit.getDirection() != Direction.DOWN && level.getBlockState(hit.getBlockPos().above()).isAir()
                && (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)
                || state.is(Blocks.MYCELIUM));
    }

    /** A held BlockItem owns right-click priority over automatic belt tools. */
    private static boolean shouldPreserveHeldBlockItem(ServerPlayer player, Level level,
                                                        BlockHitResult hit, ItemStack held) {
        return held.getItem() instanceof BlockItem;
    }

    private static boolean isShearableTarget(Entity entity) {
        return entity instanceof Sheep || entity instanceof MushroomCow || entity instanceof SnowGolem;
    }

    private static int findShears(NeoForgeBeltInventory belt) {
        if (belt == null) return -1;
        for (int i = 0; i < belt.getContainerSize(); i++) if (belt.getItem(i).is(Items.SHEARS)) return i;
        return -1;
    }

    private static boolean isRightClickProjectile(ItemStack stack) {
        return stack.is(Items.EGG) || stack.is(Items.SNOWBALL) || stack.is(Items.ENDER_PEARL)
                || stack.is(Items.EXPERIENCE_BOTTLE) || stack.is(Items.SPLASH_POTION)
                || stack.is(Items.LINGERING_POTION);
    }

    private static boolean hasNativeRightClickAction(ItemStack stack) {
        return !stack.isEmpty() && (stack.getUseAnimation() != ItemUseAnimation.NONE
                || stack.getItem() instanceof BucketItem || stack.is(Items.MILK_BUCKET)
                || stack.is(Items.POWDER_SNOW_BUCKET) || isRightClickProjectile(stack));
    }
}
