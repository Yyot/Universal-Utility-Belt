package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeBeltMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Client-side automatic mining tool selection ported from the Fabric behavior. */
public final class NeoForgeAutoToolHandler {
    private static BlockPos lastTarget;
    private static int cooldown;
    private static BlockPos lastAttackedCropPos;
    private static int cropProtectionTicks;
    private static boolean selectionPending;
    private static int retryTicks;

    private NeoForgeAutoToolHandler() {}

    public static void tick(Minecraft client) {
        if (client.player == null || client.level == null) return;
        if (!NeoForgeClientEvents.powerEnabled() || !NeoForgeClientConfig.beltToolUse()) {
            reset();
            return;
        }
        if (client.player.isUsingItem()) return;
        // Detect an actual crop break at the position we were attacking.
        // Merely looking away from an intact crop must not start the delay.
        if (lastAttackedCropPos != null
                && !(client.level.getBlockState(lastAttackedCropPos).getBlock() instanceof CropBlock)) {
            cropProtectionTicks = 12;
            lastAttackedCropPos = null;
        }

        if (!client.options.keyAttack.isDown()) {
            // Preserve the harvest delay across attack release; it resumes if
            // the player starts another mining action immediately afterward.
            lastTarget = null;
            selectionPending = false;
            retryTicks = 0;
            return;
        }

        if (cropProtectionTicks > 0) {
            cropProtectionTicks--;
            selectionPending = false;
            retryTicks = 0;
            if (cropProtectionTicks > 0) {
                lastTarget = client.hitResult instanceof BlockHitResult currentHit
                        && currentHit.getType() == HitResult.Type.BLOCK
                        ? currentHit.getBlockPos() : null;
                if (cooldown > 0) cooldown--;
                return;
            }
            lastTarget = null;
        }

        if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            lastTarget = null;
            selectionPending = false;
            retryTicks = 0;
            return;
        }

        BlockPos target = hit.getBlockPos();
        BlockState state = client.level.getBlockState(target);
        if (state.getBlock() instanceof CropBlock) {
            lastAttackedCropPos = target.immutable();
        }

        if (cooldown > 0) { cooldown--; return; }
        if (target.equals(lastTarget)) {
            if (!selectionPending) return;
            if (++retryTicks < 20) return;
            retryTicks = 0;
            selectionPending = false;
            lastTarget = null;
        } else {
            selectionPending = false;
            retryTicks = 0;
            lastTarget = target;
        }

        if (NeoForgeClientConfig.permanentToolSlotEnabled())
            client.player.getInventory().setSelectedSlot(NeoForgeClientConfig.permanentToolSlot());
        ItemStack held = client.player.getMainHandItem();
        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(
                NeoForgeBeltMenu.findBeltStack(client.player));
        int best = findBestTool(belt, state, client);
        if (best < 0) {
            // Return the previous automatic loan when the new block has no suitable belt tool.
            if (!isSuitableTool(held, state)) NeoForgeClientNetwork.returnAutomaticTools();
            return;
        }

        ItemStack candidate = belt.getItem(best);
        if (isSuitableTool(held, state)
                && effectiveSpeed(held, state, client) >= effectiveSpeed(candidate, state, client) * 0.95F) {
            return;
        }

        NeoForgeClientNetwork.toggleBeltSlot(best, true, true);
        selectionPending = true;
        retryTicks = 0;
        cooldown = 8;
    }

    /** Stops a pending auto-selection from immediately reclaiming the tool after manual hotbar navigation. */
    public static void onHotbarFocusChanged(Minecraft client) {
        selectionPending = false;
        retryTicks = 0;
        cooldown = 0;
        if (client != null && client.options.keyAttack.isDown()
                && client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            lastTarget = hit.getBlockPos();
        } else {
            lastTarget = null;
        }
    }

    public static boolean isSelectionPending() { return selectionPending; }

    private static void reset() {
        lastTarget = null;
        lastAttackedCropPos = null;
        cropProtectionTicks = 0;
        selectionPending = false;
        retryTicks = 0;
    }

    private static boolean isSuitableTool(ItemStack stack, BlockState state) {
        if (stack.isEmpty()) return false;
        if (state.getBlock() instanceof CropBlock) return stack.is(ItemTags.HOES);
        if (state.is(BlockTags.MINEABLE_WITH_AXE) && stack.is(ItemTags.AXES))
            return stack.isCorrectToolForDrops(state);
        if (state.is(BlockTags.MINEABLE_WITH_PICKAXE) && stack.is(ItemTags.PICKAXES))
            return stack.isCorrectToolForDrops(state);
        if (state.is(BlockTags.MINEABLE_WITH_SHOVEL) && stack.is(ItemTags.SHOVELS))
            return stack.isCorrectToolForDrops(state);
        if (state.is(BlockTags.MINEABLE_WITH_HOE) && stack.is(ItemTags.HOES))
            return stack.isCorrectToolForDrops(state);
        return state.is(BlockTags.LEAVES) && stack.is(Items.SHEARS);
    }

    private static int findBestTool(NeoForgeBeltInventory belt, BlockState state, Minecraft client) {
        if (belt == null || state == null || client.level == null) return -1;
        var efficiency = client.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.EFFICIENCY);
        float fastest = 0.0F;
        for (int i = 0; i < belt.getContainerSize(); i++) {
            ItemStack candidate = belt.getItem(i);
            if (isSuitableTool(candidate, state))
                fastest = Math.max(fastest, effectiveSpeed(candidate, state, efficiency));
        }
        if (fastest <= 0.0F) return -1;
        float floor = fastest * 0.95F;
        int bestSlot = -1;
        float bestDurability = -1.0F;
        for (int i = 0; i < belt.getContainerSize(); i++) {
            ItemStack candidate = belt.getItem(i);
            if (!isSuitableTool(candidate, state) || effectiveSpeed(candidate, state, efficiency) < floor) continue;
            int maxDamage = candidate.getMaxDamage();
            float durability = maxDamage <= 0 ? 1.0F
                    : Math.max(0.0F, (float)(maxDamage - candidate.getDamageValue()) / maxDamage);
            if (bestSlot < 0 || durability > bestDurability) {
                bestSlot = i;
                bestDurability = durability;
            }
        }
        return bestSlot;
    }

    private static float effectiveSpeed(ItemStack stack, BlockState state, Minecraft client) {
        var efficiency = client.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.EFFICIENCY);
        return effectiveSpeed(stack, state, efficiency);
    }

    private static float effectiveSpeed(ItemStack stack, BlockState state,
            net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> efficiency) {
        float speed = stack.getDestroySpeed(state);
        int level = EnchantmentHelper.getItemEnchantmentLevel(efficiency, stack);
        if (speed > 1.0F && level > 0) speed += level * level + 1;
        return speed;
    }
}
