package com.universalutilitybelt.client;

import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.client.screen.BeltScreen;
import com.universalutilitybelt.client.screen.RadialMenuScreen;
import com.universalutilitybelt.client.screen.BeltSettingsScreen;
import com.universalutilitybelt.client.compat.PunchyCompat;
import com.universalutilitybelt.client.BeltClientConfig;
import com.universalutilitybelt.inventory.BeltContainer;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.item.UtilityBeltItem;
import com.universalutilitybelt.network.OpenBeltPayload;
import com.universalutilitybelt.network.DepositHeldItemPayload;
import com.universalutilitybelt.network.SelectBeltSlotPayload;
import com.universalutilitybelt.network.SwapInventoryToolPayload;
import com.universalutilitybelt.network.SwapHotbarToolPayload;
import com.universalutilitybelt.network.RecoverCachedItemPayload;
import com.universalutilitybelt.network.SetAutoReturnPayload;
import com.universalutilitybelt.network.SetUseOptionsPayload;
import com.universalutilitybelt.network.ToggleActiveBeltSlotPayload;
import com.universalutilitybelt.network.SelectHotbarSlotPayload;
import eu.pb4.trinkets.api.TrinketsApi;
import eu.pb4.trinkets.api.TrinketInventory;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.Registry;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.phys.HitResult;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

public class UniversalUtilityBeltClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "controls"));
    public static KeyMapping OPEN_BELT, RADIAL_MENU, CYCLE_MODE, TOGGLE_ENABLED, RECOVER_CACHED, OPEN_SETTINGS;
    public enum Mode { AUTOMATIC, MANUAL, PASSIVE }
    private static Mode mode = Mode.AUTOMATIC;
    private static boolean enabled = true;
    private static int autoCooldown = 0;
    private static BlockPos lastTarget = null;
    private static int lastObservedSelectedSlot = -1;
    private static int pendingSpyglassSlot = -1;
    private static boolean spyglassUseStarted = false;
    private static int spyglassHoldTicks = 0;
    private static int pendingToolUseSlot = -1;
    private static Item pendingToolUseExpectedItem = null;
    private static boolean pendingToolUseBorrowed = false;
    private static boolean pendingToolUseInteractionSent = false;

    private static BeltInventory findBelt(Minecraft client) {
        if (client.player == null) return null;
        ItemStack equipped = ItemStack.EMPTY;
        var attachment = TrinketsApi.getAttachment(client.player);
        if (attachment != null) {
            var groups = attachment.getInventory();
            var legs = groups.get("legs");
            if (legs != null) {
                TrinketInventory beltSlot = legs.get("belt");
                if (beltSlot != null && beltSlot.getContainerSize() > 0) equipped = beltSlot.getItem(0);
            }
        }
        if (!equipped.isEmpty()) return UtilityBeltItem.getInventory(equipped);
        for (int i = 0; i < client.player.getInventory().getContainerSize(); i++) {
            ItemStack stack = client.player.getInventory().getItem(i);
            if (stack.getItem() instanceof UtilityBeltItem) return UtilityBeltItem.getInventory(stack);
        }
        return null;
    }

    @Override public void onInitializeClient() {
        Registry.register(
                BuiltInClientRegistries.MENU_SCREEN,
                Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "belt_menu"),
                (MenuScreens.ScreenConstructor<BeltContainer, BeltScreen>) BeltScreen::new
        );
        BeltClientConfig.load();
        PunchyCompat.initialize();
        OPEN_BELT = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.universalutilitybelt.open_belt", InputConstants.KEY_B, CATEGORY));
        RADIAL_MENU = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.universalutilitybelt.radial_menu", InputConstants.KEY_R, CATEGORY));
        CYCLE_MODE = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.universalutilitybelt.cycle_mode", InputConstants.KEY_G, CATEGORY));
        TOGGLE_ENABLED = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.universalutilitybelt.toggle_enabled", InputConstants.KEY_H, CATEGORY));
        RECOVER_CACHED = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.universalutilitybelt.recover_cached", InputConstants.KEY_V, CATEGORY));
        OPEN_SETTINGS = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.universalutilitybelt.open_settings", InputConstants.KEY_K, CATEGORY));

        ClientPlayNetworking.registerGlobalReceiver(SelectHotbarSlotPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    if (context.client().player != null && payload.slot() >= 0 && payload.slot() < 9)
                        context.client().player.getInventory().setSelectedSlot(payload.slot());
                }));

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            for (int slot = 0; slot < 9; slot++) ClientPlayNetworking.send(new SetAutoReturnPayload(slot, BeltClientConfig.autoReturn(slot)));
            ClientPlayNetworking.send(new SetUseOptionsPayload(BeltClientConfig.beltToolUse(), BeltClientConfig.spyglass(), BeltClientConfig.dirtRightClickShovel()));
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Notify the server immediately when the player scrolls to another
            // hotbar slot, so an automatically borrowed belt item is returned
            // and the displaced stack is restored without waiting for a server tick.
            if (client.player == null) {
                lastObservedSelectedSlot = -1;
            } else {
                int selectedSlot = client.player.getInventory().getSelectedSlot();
                if (lastObservedSelectedSlot == -1) {
                    lastObservedSelectedSlot = selectedSlot;
                } else if (selectedSlot != lastObservedSelectedSlot) {
                    lastObservedSelectedSlot = selectedSlot;
                    ClientPlayNetworking.send(new SelectBeltSlotPayload(-1));
                }
            }
            while (OPEN_BELT.consumeClick()) {
                if (InputConstants.isKeyDown(InputConstants.KEY_LCONTROL)
                        || InputConstants.isKeyDown(InputConstants.KEY_RCONTROL)) {
                    ClientPlayNetworking.send(new DepositHeldItemPayload());
                }
                else ClientPlayNetworking.send(new OpenBeltPayload());
            }
            while (RECOVER_CACHED.consumeClick()) ClientPlayNetworking.send(new RecoverCachedItemPayload());
            while (OPEN_SETTINGS.consumeClick()) client.gui.setScreen(new BeltSettingsScreen(null, findBelt(client)));
            while (RADIAL_MENU.consumeClick()) {
                if (client.player != null && findBelt(client) != null) client.gui.setScreen(new RadialMenuScreen(findBelt(client)));
            }
            while (CYCLE_MODE.consumeClick()) {
                mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length];
                if (client.player != null) client.player.sendOverlayMessage(Component.translatable("mode.universalutilitybelt." + mode.name().toLowerCase()));
            }
            while (TOGGLE_ENABLED.consumeClick()) {
                enabled = !enabled;
                if (client.player != null) client.player.sendOverlayMessage(Component.translatable(enabled ? "mode.universalutilitybelt.enabled" : "mode.universalutilitybelt.disabled"));
            }
            tickBeltToolUse(client);
            tickBeltSpyglass(client);
            if (enabled && mode == Mode.AUTOMATIC) tickAutomatic(client);
        });
    }


    /**
     * Borrow the matching belt tool into the selected hand so the normal vanilla
     * right-click path performs the action. Releasing right-click leaves the tool
     * selected; the existing active-selection system returns it when the player
     * switches tools or explicitly puts it away.
     */
    private static void tickBeltToolUse(Minecraft client) {
        if (client.player == null || client.level == null || client.gameMode == null) {
            pendingToolUseSlot = -1;
            pendingToolUseExpectedItem = null;
            pendingToolUseBorrowed = false;
            pendingToolUseInteractionSent = false;
            return;
        }

        boolean held = client.options.keyUse.isDown();
        if (!held) {
            // Releasing right-click ends only the click, not the tool selection.
            // Keep the borrowed tool in the selected hand; the normal active
            // selection system returns it when the player switches tools or
            // explicitly puts it away.
            pendingToolUseSlot = -1;
            pendingToolUseBorrowed = false;
            pendingToolUseInteractionSent = false;
            return;
        }
        if (!BeltClientConfig.beltToolUse()) return;

        if (pendingToolUseSlot >= 0) {
            ItemStack hand = client.player.getMainHandItem();
            if (pendingToolUseExpectedItem != null && hand.is(pendingToolUseExpectedItem)) {
                pendingToolUseBorrowed = true;
                if (!pendingToolUseInteractionSent) {
                    if (client.hitResult instanceof BlockHitResult blockHit
                            && blockHit.getType() == HitResult.Type.BLOCK) {
                        client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, blockHit);
                        pendingToolUseInteractionSent = true;
                    } else if (client.hitResult instanceof EntityHitResult entityHit) {
                        client.gameMode.interact(client.player, entityHit.getEntity(), entityHit, InteractionHand.MAIN_HAND);
                        pendingToolUseInteractionSent = true;
                    }
                }
            }
            return;
        }

        // Only leave the interaction to vanilla when the held tool matches the
        // action selected for this target. A hoe left in hand must not override
        // Shovel/Path mode (and vice versa) after the player changes the toggle.
        if (isCurrentHandToolForTarget(client)) return;

        BeltInventory belt = findBelt(client);
        int slot = findRightClickTool(belt, client);
        if (slot < 0) return;

        pendingToolUseSlot = slot;
        pendingToolUseExpectedItem = belt.getItem(slot).getItem();
        pendingToolUseBorrowed = false;
        pendingToolUseInteractionSent = false;
        ClientPlayNetworking.send(new ToggleActiveBeltSlotPayload(slot, false));
    }

    private static boolean isToolUseStack(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(ItemTags.AXES) || stack.is(ItemTags.HOES)
                || stack.is(ItemTags.SHOVELS) || stack.is(Items.BRUSH) || stack.is(Items.SHEARS));
    }

    private static boolean isCurrentHandToolForTarget(Minecraft client) {
        ItemStack hand = client.player.getMainHandItem();
        if (hand.isEmpty() || client.hitResult == null) return false;

        if (client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockState state = client.level.getBlockState(hit.getBlockPos());

            if (BeltClientConfig.dirtRightClickShovel()) {
                if (isShovelTarget(state, client, hit) && hand.is(ItemTags.SHOVELS)) return true;
            } else if (isHoeTarget(state, client, hit) && hand.is(ItemTags.HOES)) {
                return true;
            }

            if ((state.is(BlockTags.LOGS) || state.is(BlockTags.MINEABLE_WITH_AXE))
                    && hand.is(ItemTags.AXES)) return true;
            return state.is(BlockTags.SNIFFER_DIGGABLE_BLOCK) && hand.is(Items.BRUSH);
        }

        if (client.hitResult instanceof EntityHitResult hit) {
            Entity target = hit.getEntity();
            return (target instanceof Sheep || target instanceof MushroomCow || target instanceof SnowGolem)
                    && hand.is(Items.SHEARS);
        }
        return false;
    }

    // Use explicit vanilla block checks so this remains compatible with 26.4 mappings.
    // Grass blocks are valid for both actions; the setting below chooses one.
    private static boolean isHoeTarget(BlockState state, Minecraft client, BlockHitResult hit) {
        if (hit.getDirection() == net.minecraft.core.Direction.DOWN
                || !client.level.getBlockState(hit.getBlockPos().above()).isAir()) return false;
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.ROOTED_DIRT);
    }

    private static boolean isShovelTarget(BlockState state, Minecraft client, BlockHitResult hit) {
        return hit.getDirection() != net.minecraft.core.Direction.DOWN
                && client.level.getBlockState(hit.getBlockPos().above()).isAir()
                && (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)
                || state.is(Blocks.MYCELIUM));
    }

    private static int findRightClickTool(BeltInventory belt, Minecraft client) {
        if (belt == null || client.hitResult == null) return -1;
        if (client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockState state = client.level.getBlockState(hit.getBlockPos());
            for (int i = 0; i < belt.getContainerSize(); i++) {
                ItemStack tool = belt.getItem(i);
                if (BeltClientConfig.dirtRightClickShovel()) {
                    if (tool.is(ItemTags.SHOVELS) && isShovelTarget(state, client, hit)) return i;
                } else {
                    if (tool.is(ItemTags.HOES) && isHoeTarget(state, client, hit)) return i;
                }
                if (!BeltClientConfig.dirtRightClickShovel()
                        && tool.is(ItemTags.HOES) && !isHoeTarget(state, client, hit)
                        && state.is(BlockTags.MINEABLE_WITH_HOE)) return i;
                if (tool.is(ItemTags.AXES)
                        && (state.is(BlockTags.LOGS) || state.is(BlockTags.MINEABLE_WITH_AXE))) return i;
                if (tool.is(Items.BRUSH) && state.is(BlockTags.SNIFFER_DIGGABLE_BLOCK)) return i;
            }
        }
        if (client.hitResult instanceof EntityHitResult hit) {
            Entity target = hit.getEntity();
            if (target instanceof Sheep || target instanceof MushroomCow || target instanceof SnowGolem) {
                for (int i = 0; i < belt.getContainerSize(); i++)
                    if (belt.getItem(i).is(Items.SHEARS)) return i;
            }
        }
        return -1;
    }

    /**
     * Borrow the belt spyglass only while right-click is held. Once the normal
     * vanilla item-use state begins, Minecraft owns the zoom/release lifecycle;
     * on release we return the borrowed spyglass and restore the previous slot.
     */
    private static void tickBeltSpyglass(Minecraft client) {
        if (client.player == null || client.level == null || client.gameMode == null) {
            pendingSpyglassSlot = -1;
            spyglassUseStarted = false;
            return;
        }

        boolean held = client.options.keyUse.isDown();
        ItemStack mainHand = client.player.getMainHandItem();

        if (!held) {
            spyglassHoldTicks = 0;
            if (pendingSpyglassSlot >= 0 && spyglassUseStarted && !client.player.isUsingItem()) {
                ClientPlayNetworking.send(new ToggleActiveBeltSlotPayload(pendingSpyglassSlot, false));
            }
            pendingSpyglassSlot = -1;
            spyglassUseStarted = false;
            return;
        }

        if (!BeltClientConfig.spyglass()) {
            spyglassHoldTicks = 0;
            return;
        }

        // Give right-click tool actions priority, and only borrow the spyglass
        // after the configured hold delay has elapsed.
        // Work actions always take priority over the spyglass. Mining uses
        // the attack key; right-click tools use the use key and may already be
        // selected in the hand rather than waiting for a belt-tool swap.
        boolean usingWorkTool = client.options.keyUse.isDown()
                && (isToolUseStack(mainHand) || isCurrentHandToolForTarget(client));
        boolean activelyUsingWorkTool = client.player.isUsingItem() && isToolUseStack(mainHand);
        if (client.options.keyAttack.isDown() || pendingToolUseSlot >= 0
                || hasBeltToolTarget(client) || usingWorkTool || activelyUsingWorkTool) {
            spyglassHoldTicks = 0;
            return;
        }
        spyglassHoldTicks++;
        if (spyglassHoldTicks < BeltClientConfig.spyglassDelayTicks()) return;

        if (client.player.isUsingItem()) {
            if (mainHand.is(Items.SPYGLASS)) {
                spyglassUseStarted = true;
                return;
            }
            // Borrowing the spyglass replaces the currently held stack through
            // the normal active-item cache. End any in-progress use first (food,
            // bows, shields, etc.) so the belt spyglass can enter vanilla use.
            client.player.stopUsingItem();
        }

        if (pendingSpyglassSlot >= 0) {
            if (mainHand.is(Items.SPYGLASS)) spyglassUseStarted = true;
            return;
        }

        BeltInventory belt = findBelt(client);
        if (belt == null) return;
        for (int slot = 0; slot < belt.getContainerSize(); slot++) {
            if (belt.getItem(slot).is(Items.SPYGLASS)) {
                pendingSpyglassSlot = slot;
                ClientPlayNetworking.send(new ToggleActiveBeltSlotPayload(slot, false));
                return;
            }
        }
    }

    private static boolean hasBeltToolTarget(Minecraft client) {
        if (!BeltClientConfig.beltToolUse() || client.player == null || client.level == null) return false;
        BeltInventory belt = findBelt(client);
        if (belt == null) return false;

        if (client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockState state = client.level.getBlockState(hit.getBlockPos());
            for (int i = 0; i < belt.getContainerSize(); i++) {
                ItemStack tool = belt.getItem(i);
                if (tool.is(ItemTags.AXES)
                        && (state.is(BlockTags.LOGS) || state.is(BlockTags.MINEABLE_WITH_AXE))) return true;
                if (BeltClientConfig.dirtRightClickShovel()) {
                    if (tool.is(ItemTags.SHOVELS) && isShovelTarget(state, client, hit)) return true;
                } else {
                    if (tool.is(ItemTags.HOES) && isHoeTarget(state, client, hit)) return true;
                }
                if (!BeltClientConfig.dirtRightClickShovel()
                        && tool.is(ItemTags.HOES) && !isHoeTarget(state, client, hit)
                        && state.is(BlockTags.MINEABLE_WITH_HOE)) return true;
                if (tool.is(Items.BRUSH) && state.is(BlockTags.SNIFFER_DIGGABLE_BLOCK)) return true;
            }
        }

        if (client.hitResult instanceof EntityHitResult hit) {
            Entity target = hit.getEntity();
            if (target instanceof Sheep || target instanceof MushroomCow || target instanceof SnowGolem) {
                for (int i = 0; i < belt.getContainerSize(); i++)
                    if (belt.getItem(i).is(Items.SHEARS)) return true;
            }
        }
        return false;
    }

    private static void tickAutomatic(Minecraft client) {
        if (client.player == null || client.level == null) return;

        // Wait until the player actually holds the mine/attack control.
        // Looking at a block alone must never switch the selected tool.
        if (!client.options.keyAttack.isDown()) {
            lastTarget = null;
            return;
        }

        if (autoCooldown > 0) { autoCooldown--; return; }
        if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) { lastTarget = null; return; }
        if (hit.getBlockPos().equals(lastTarget)) return;
        lastTarget = hit.getBlockPos();

        BlockState state = client.level.getBlockState(hit.getBlockPos());
        Inventory playerInventory = client.player.getInventory();
        int selectedSlot = playerInventory.getSelectedSlot();
        ItemStack held = playerInventory.getItem(selectedSlot);

        // Keep the currently held item if it is already suitable.
        if (isSuitableTool(held, state)) return;

        // Prefer a suitable tool already in the hotbar. This avoids needlessly
        // swapping a belt item into the selected slot when the player owns the
        // right tool in another hotbar slot.
        for (int slot = 0; slot < 9; slot++) {
            if (slot == selectedSlot) continue;
            if (isSuitableTool(playerInventory.getItem(slot), state)) {
                playerInventory.setSelectedSlot(slot);
                autoCooldown = 8;
                return;
            }
        }

        // If the suitable tool is in the main inventory, swap it into
        // the currently selected hotbar slot before reaching for the belt.
        // This preserves the displaced stack in the tool's original slot.
        for (int slot = 9; slot < playerInventory.getContainerSize(); slot++) {
            if (isSuitableTool(playerInventory.getItem(slot), state)) {
                ClientPlayNetworking.send(new SwapInventoryToolPayload(slot));
                autoCooldown = 8;
                return;
            }
        }

        // No suitable tool in the hotbar or main inventory: pull from the belt.
        BeltInventory belt = findBelt(client);
        if (belt == null) return;
        int best = findBestTool(belt, state);
        if (best >= 0) {
            // If the selected working slot is empty, first move an existing
            // hotbar tool (for example, the shovel just used) into it. On the
            // next pass the belt tool replaces that tool in the same slot,
            // returning the displaced tool to its belt slot.
            if (held.isEmpty()) {
                for (int slot = 0; slot < 9; slot++) {
                    if (slot == selectedSlot) continue;
                    ItemStack candidate = playerInventory.getItem(slot);
                    if (isToolStack(candidate)) {
                        ClientPlayNetworking.send(new SwapHotbarToolPayload(slot));
                        lastTarget = null;
                        autoCooldown = 8;
                        return;
                    }
                }
            }
            ClientPlayNetworking.send(new SelectBeltSlotPayload(best));
            autoCooldown = 8;
        }
    }

    private static boolean isToolStack(ItemStack stack) {
        return !stack.isEmpty() && (
                stack.is(ItemTags.AXES) ||
                stack.is(ItemTags.PICKAXES) ||
                stack.is(ItemTags.SHOVELS) ||
                stack.is(ItemTags.HOES) ||
                stack.is(net.minecraft.world.item.Items.SHEARS)
        );
    }

    private static boolean isSuitableTool(ItemStack stack, BlockState state) {
        if (stack.isEmpty()) return false;
        if (stack.isCorrectToolForDrops(state)) return true;
        if (state.is(BlockTags.MINEABLE_WITH_AXE) && stack.is(ItemTags.AXES)) return true;
        if (state.is(BlockTags.MINEABLE_WITH_PICKAXE) && stack.is(ItemTags.PICKAXES)) return true;
        if (state.is(BlockTags.MINEABLE_WITH_SHOVEL) && stack.is(ItemTags.SHOVELS)) return true;
        if (state.is(BlockTags.MINEABLE_WITH_HOE) && stack.is(ItemTags.HOES)) return true;
        return state.is(BlockTags.LEAVES) && stack.is(net.minecraft.world.item.Items.SHEARS);
    }

    public static int findBestTool(BeltInventory belt, BlockState state) {
        for (int i = 0; i < belt.getContainerSize(); i++) {
            if (isSuitableTool(belt.getItem(i), state)) return i;
        }
        return -1;
    }}
