package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeBeltMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Client-side automatic mining tool selection kept in parity with Fabric. */
public final class NeoForgeAutoToolHandler {
    private static BlockPos lastTarget;
    private static int cooldown;
    private static BlockPos lastAttackedCropPos;
    private static int cropProtectionTicks;
    private static boolean selectionPending;
    private static int retryTicks;
    private static boolean combatSelectionBlockedLogged;

    private NeoForgeAutoToolHandler() {}

    public static void tick(Minecraft client) {
        if (client.player == null || client.level == null) return;
        if (!NeoForgeClientEvents.powerEnabled()) {
            reset();
            CombatProtectionHandler.reset();
            return;
        }

        // Protect melee and ranged weapons during combat before mining selection
        // can react to a crosshair briefly passing over a block.
        if (CombatProtectionHandler.shouldProtectHeldItem(client)) {
            if (!combatSelectionBlockedLogged) {
                NeoForgeBeltDebugLog.add(NeoForgeBeltDebugLog.Level.INFO, "Combat",
                        "AUTO_SELECTION_BLOCKED_COMBAT; held=" + client.player.getMainHandItem().getHoverName().getString());
                combatSelectionBlockedLogged = true;
            }
            return;
        }
        combatSelectionBlockedLogged = false;
        if (client.player.isUsingItem()) return;

        // Start the crop grace period only after the crop we were attacking is gone.
        if (lastAttackedCropPos != null
                && !(client.level.getBlockState(lastAttackedCropPos).getBlock() instanceof CropBlock)) {
            cropProtectionTicks = 12;
            lastAttackedCropPos = null;
        }

        if (!client.options.keyAttack.isDown()) {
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
        if (state.getBlock() instanceof CropBlock) lastAttackedCropPos = target.immutable();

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

        Inventory inventory = client.player.getInventory();
        int selectedSlot = NeoForgeClientConfig.permanentToolSlotEnabled()
                ? NeoForgeClientConfig.permanentToolSlot() : inventory.getSelectedSlot();
        ItemStack held = inventory.getItem(selectedSlot);

        // Restore an unsuitable automatic loan before evaluating the new mining task.
        if (isBorrowedBeltStack(held) && !isSuitableTool(held, state)) {
            NeoForgeClientNetwork.returnAutomaticTools();
            selectionPending = true;
            retryTicks = 0;
            cooldown = 2;
            return;
        }

        // Keep one working slot. If it is empty, move an existing suitable
        // hotbar tool into it instead of changing the player's selected slot.
        if (held.isEmpty()) {
            for (int slot = 0; slot < 9; slot++) {
                if (slot == selectedSlot) continue;
                ItemStack candidate = inventory.getItem(slot);
                if (isSuitableTool(candidate, state) && !isBorrowedBeltStack(candidate)) {
                    NeoForgeClientNetwork.swapHotbarTool(slot);
                    selectionPending = true;
                    retryTicks = 0;
                    cooldown = 8;
                    return;
                }
            }
        }

        // Belt tools take priority over ordinary inventory tools.
        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(
                NeoForgeBeltMenu.findBeltStack(client.player));
        int best = findBestTool(belt, state, client);
        if (best >= 0) {
            ItemStack candidate = belt.getItem(best);
            if (isSuitableTool(held, state)
                    && effectiveSpeed(held, state, client) >= effectiveSpeed(candidate, state, client) * 0.95F) {
                if (NeoForgeClientConfig.permanentToolSlotEnabled()
                        && inventory.getSelectedSlot() != selectedSlot) inventory.setSelectedSlot(selectedSlot);
                return;
            }
            NeoForgeClientNetwork.toggleBeltSlot(best, true, true);
            selectionPending = true;
            retryTicks = 0;
            cooldown = 8;
            return;
        }

        if (isSuitableTool(held, state)) {
            if (NeoForgeClientConfig.permanentToolSlotEnabled()
                    && inventory.getSelectedSlot() != selectedSlot) inventory.setSelectedSlot(selectedSlot);
            return;
        }

        // If no belt tool matches, use a suitable tool already in the hotbar.
        for (int slot = 0; slot < 9; slot++) {
            if (slot == selectedSlot) continue;
            ItemStack candidate = inventory.getItem(slot);
            if (isSuitableTool(candidate, state) && !isBorrowedBeltStack(candidate)) {
                NeoForgeClientNetwork.swapHotbarTool(slot);
                selectionPending = true;
                retryTicks = 0;
                cooldown = 8;
                return;
            }
        }

        // Main inventory slots are 9-35. Do not plain-swap a borrowed stack.
        for (int slot = 9; slot < 36; slot++) {
            ItemStack candidate = inventory.getItem(slot);
            if (isBorrowedBeltStack(candidate)) continue;
            if (isSuitableTool(candidate, state)) {
                NeoForgeClientNetwork.swapInventoryTool(slot);
                selectionPending = true;
                retryTicks = 0;
                cooldown = 8;
                return;
            }
        }
    }

    /** Prevents an automatic selection from reclaiming a tool after manual hotbar navigation. */
    public static void onHotbarFocusChanged(Minecraft client) {
        CombatProtectionHandler.manualOverride();
        combatSelectionBlockedLogged = false;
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

    public static void reset() {
        lastTarget = null;
        lastAttackedCropPos = null;
        cropProtectionTicks = 0;
        selectionPending = false;
        retryTicks = 0;
        cooldown = 0;
        combatSelectionBlockedLogged = false;
    }

    private static boolean isBorrowedBeltStack(ItemStack stack) {
        if (stack.isEmpty()) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && !data.copyTag()
                .getString("universalutilitybelt_borrowed_id").orElse("").isEmpty();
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
        return stack.is(Items.SHEARS)
                && (state.is(BlockTags.LEAVES) || state.is(BlockTags.WOOL) || state.is(Blocks.COBWEB));
    }

    private static int findBestTool(NeoForgeBeltInventory belt, BlockState state, Minecraft client) {
        if (belt == null || state == null || client == null || client.level == null) return -1;
        var efficiency = client.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.EFFICIENCY);
        float fastest = 0.0F;
        for (int i = 0; i < belt.getContainerSize(); i++) {
            ItemStack candidate = belt.getItem(i);
            if (isSuitableTool(candidate, state))
                fastest = Math.max(fastest, effectiveSpeed(candidate, state, efficiency));
        }
        if (fastest <= 0.0F) return -1;

        float comparableSpeedFloor = fastest * 0.95F;
        int bestSlot = -1;
        float bestDurability = -1.0F;
        for (int i = 0; i < belt.getContainerSize(); i++) {
            ItemStack candidate = belt.getItem(i);
            if (!isSuitableTool(candidate, state)
                    || effectiveSpeed(candidate, state, efficiency) < comparableSpeedFloor) continue;
            int maxDamage = candidate.getMaxDamage();
            float durability = maxDamage <= 0 ? 1.0F
                    : Math.max(0.0F, (float) (maxDamage - candidate.getDamageValue()) / maxDamage);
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
