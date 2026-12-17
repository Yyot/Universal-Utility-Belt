package com.universalutilitybelt;

import eu.pb4.trinkets.api.TrinketsApi;
import eu.pb4.trinkets.api.TrinketInventory;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.server.level.ServerPlayer;

/** NeoForge event adapter for the belt's non-combat right-click tools. */
public final class NeoForgeBeltRightClickHandler {
    private NeoForgeBeltRightClickHandler() {}

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !NeoForgeNetwork.isPowerEnabled(player) || !NeoForgeNetwork.isBeltToolUseEnabled(player) || event.getHand() != InteractionHand.MAIN_HAND
                || player.isSpectator() || player.isUsingItem()) return;
        ItemStack held = player.getItemInHand(event.getHand());
        if (hasNativeUse(held)) return;

        BlockHitResult hit = event.getHitVec();
        BlockState state = event.getLevel().getBlockState(hit.getBlockPos());
        if (isMatchingHeldTool(held, state)) return;

        NeoForgeBeltInventory belt = findBelt(player);
        if (belt == null) return;
        int slot = findTool(belt, state, player);
        if (slot < 0) return;

        ItemStack tool = belt.getItem(slot);
        InteractionResult result = tool.useOn(new UseOnContext(event.getLevel(), player, event.getHand(), tool, hit));
        if (result.consumesAction()) {
            belt.setItem(slot, tool.copy());
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }

    public static void onRightClickEntity(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !NeoForgeNetwork.isPowerEnabled(player) || !NeoForgeNetwork.isBeltToolUseEnabled(player) || event.getHand() != InteractionHand.MAIN_HAND
                || player.isSpectator() || player.isUsingItem()) return;
        if (!(event.getTarget() instanceof LivingEntity target)) return;
        String targetType = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString();
        if (!(targetType.equals("minecraft:sheep") || targetType.equals("minecraft:mooshroom")
                || targetType.equals("minecraft:snow_golem"))) return;
        if (hasNativeUse(player.getItemInHand(event.getHand()))) return;

        NeoForgeBeltInventory belt = findBelt(player);
        if (belt == null) return;
        int slot = -1;
        for (int i = 0; i < belt.getContainerSize(); i++) {
            if (belt.getItem(i).is(Items.SHEARS)) { slot = i; break; }
        }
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

    private static NeoForgeBeltInventory findBelt(ServerPlayer player) {
        var attachment = TrinketsApi.getAttachment(player);
        if (attachment != null) {
            TrinketInventory slot = attachment.getInventory("legs/belt");
            if (slot != null && slot.getContainerSize() > 0
                    && slot.getItem(0).getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)
                return new NeoForgeBeltInventory(slot.getItem(0));
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)
                return new NeoForgeBeltInventory(stack);
        }
        return null;
    }

    private static boolean hasNativeUse(ItemStack stack) {
        return !stack.isEmpty() && (stack.getUseAnimation() != ItemUseAnimation.NONE
                || stack.getItem() instanceof net.minecraft.world.item.BucketItem
                || stack.is(Items.MILK_BUCKET) || stack.is(Items.POWDER_SNOW_BUCKET)
                || stack.is(Items.EGG) || stack.is(Items.SNOWBALL) || stack.is(Items.ENDER_PEARL)
                || stack.is(Items.EXPERIENCE_BOTTLE) || stack.is(Items.SPLASH_POTION)
                || stack.is(Items.LINGERING_POTION));
    }

    private static boolean isMatchingHeldTool(ItemStack held, BlockState state) {
        return held.is(ItemTags.AXES) && (state.is(BlockTags.LOGS) || state.is(BlockTags.MINEABLE_WITH_AXE))
                || held.is(ItemTags.HOES) || held.is(ItemTags.SHOVELS)
                || held.is(Items.BRUSH) && state.getBlock() instanceof BrushableBlock;
    }

    private static int findTool(NeoForgeBeltInventory belt, BlockState state, ServerPlayer player) {
        for (int i = 0; i < belt.getContainerSize(); i++) {
            ItemStack stack = belt.getItem(i);
            if (stack.is(ItemTags.AXES) && (state.is(BlockTags.LOGS) || state.is(BlockTags.MINEABLE_WITH_AXE)))
                return i;
            if (stack.is(Items.BRUSH) && state.getBlock() instanceof BrushableBlock) return i;
            if (!NeoForgeNetwork.useDirtShovel(player) && stack.is(ItemTags.HOES) && (state.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)
                    || state.is(net.minecraft.world.level.block.Blocks.DIRT)
                    || state.is(net.minecraft.world.level.block.Blocks.COARSE_DIRT)
                    || state.is(net.minecraft.world.level.block.Blocks.ROOTED_DIRT))) return i;
            if (NeoForgeNetwork.useDirtShovel(player) && stack.is(ItemTags.SHOVELS) && (state.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)
                    || state.is(net.minecraft.world.level.block.Blocks.DIRT)
                    || state.is(net.minecraft.world.level.block.Blocks.COARSE_DIRT)
                    || state.is(net.minecraft.world.level.block.Blocks.PODZOL)
                    || state.is(net.minecraft.world.level.block.Blocks.MYCELIUM))) return i;
        }
        return -1;
    }
}
