package com.universalutilitybelt.client;

import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.client.screen.BeltScreen;
import com.universalutilitybelt.client.screen.RadialMenuScreen;
import com.universalutilitybelt.client.screen.BeltSettingsScreen;
import com.universalutilitybelt.client.screen.BeltDebugScreen;
import com.universalutilitybelt.client.compat.PunchyCompat;
import com.universalutilitybelt.client.BeltClientConfig;
import com.universalutilitybelt.inventory.BeltContainer;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.item.UtilityBeltItem;
import com.universalutilitybelt.network.OpenBeltPayload;
import com.universalutilitybelt.network.DepositHeldItemPayload;
import com.universalutilitybelt.network.DepositCursorItemPayload;
import com.universalutilitybelt.network.SelectBeltSlotPayload;
import com.universalutilitybelt.network.SwapInventoryToolPayload;
import com.universalutilitybelt.network.SwapHotbarToolPayload;
import com.universalutilitybelt.network.RecoverCachedItemPayload;
import com.universalutilitybelt.network.SetAutoReturnPayload;
import com.universalutilitybelt.network.SetUseOptionsPayload;
import com.universalutilitybelt.network.SetPermanentToolSlotPayload;
import com.universalutilitybelt.network.ToggleActiveBeltSlotPayload;
import com.universalutilitybelt.network.SelectHotbarSlotPayload;
import com.universalutilitybelt.compat.AccessoryCompat;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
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
    public static KeyMapping OPEN_BELT, DEPOSIT_HELD, RADIAL_MENU, TOGGLE_ENABLED, RECOVER_CACHED, OPEN_SETTINGS, DEBUG_WINDOW, VISUAL_DEBUG;
    private static boolean enabled = true;
    private static int autoCooldown = 0;
    private static BlockPos lastTarget = null;
    private static BlockPos lastAttackedCropPos = null;
    private static int cropHarvestDelayTicks = 0;
    private static int lastObservedSelectedSlot = -1;
    private static int pendingSpyglassSlot = -1;
    private static boolean spyglassUseStarted = false;
    private static int spyglassHoldTicks = 0;
    private static Item lastProjectileItem = null;
    private static int lastProjectileCount = -1;
    private static int projectileQuietTicks = 0;
    private static boolean projectileWasConsumed = false;
    private static BlockPos lastIgnoredRightClickTarget = null;
    private static boolean lastNativeRightClickLogged = false;
    private static final int MIN_PROJECTILE_QUIET_TICKS = 20;
    private static int pendingToolUseSlot = -1;
    private static Item pendingToolUseExpectedItem = null;
    private static boolean pendingToolUseBorrowed = false;
    private static boolean pendingToolUseInteractionSent = false;
    private static int pendingToolUseTicks = 0;
    /** Preserve native non-BlockItem right-click actions until the use button is released. */
    private static void markNativeRightClickAttempt() {
        PlacementLatch.placed = true;
        pendingToolUseSlot = -1;
        pendingToolUseExpectedItem = null;
        pendingToolUseBorrowed = false;
        pendingToolUseInteractionSent = false;
        pendingToolUseTicks = 0;
    }

    /** Called before vanilla placement, before a BlockItem stack can be consumed. */
    public static void markBlockPlacementAttempt() {
        pendingToolUseSlot = -1;
        pendingToolUseExpectedItem = null;
        pendingToolUseBorrowed = false;
        pendingToolUseInteractionSent = false;
        pendingToolUseTicks = 0;
    }
    private static boolean automaticSelectionPending = false;
    private static boolean combatSelectionBlockedLogged = false;
    private static int automaticSelectionRetryTicks = 0;

    private static boolean isImmatureCrop(BlockState state) {
        if (!state.is(BlockTags.CROPS)) return false;
        // Standard crops use an integer "age" property, with each crop's own
        // maximum age (wheat, beetroot, nether wart, etc.). Protect only while
        // below that block's mature state; mature crops remain normally breakable.
        for (var property : state.getProperties()) {
            if (property instanceof IntegerProperty age && "age".equals(age.getName())) {
                int currentAge = state.getValue(age);
                int maxAge = age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(currentAge);
                return currentAge < maxAge;
            }
        }
        return false;
    }

    public static BeltInventory findBelt(Minecraft client) {
        if (client.player == null) return null;
        ItemStack equipped = AccessoryCompat.getEquippedBelt(client.player);

        // Prefer a belt that actually contains tools. An empty belt earlier in
        // inventory order must not hide a stocked belt in a later slot.
        ItemStack firstEmptyBelt = ItemStack.EMPTY;
        if (equipped.getItem() instanceof UtilityBeltItem) {
            BeltInventory equippedInventory = UtilityBeltItem.getInventory(equipped);
            if (!equippedInventory.isEmpty()) return equippedInventory;
            firstEmptyBelt = equipped;
        }
        for (int i = 0; i < client.player.getInventory().getContainerSize(); i++) {
            ItemStack stack = client.player.getInventory().getItem(i);
            if (!(stack.getItem() instanceof UtilityBeltItem)) continue;
            if (firstEmptyBelt.isEmpty()) firstEmptyBelt = stack;
            BeltInventory candidate = UtilityBeltItem.getInventory(stack);
            if (!candidate.isEmpty()) return candidate;
        }
        return firstEmptyBelt.isEmpty() ? null : UtilityBeltItem.getInventory(firstEmptyBelt);
    }

    /** Update the master power state from either the settings screen or keybind. */
    public static void setBeltEnabled(boolean value) {
        enabled = value;
        BeltClientConfig.setBeltEnabled(value);
        if (Minecraft.getInstance().player != null) {
            ClientPlayNetworking.send(new SetUseOptionsPayload(value, BeltClientConfig.beltToolUse(),
                    BeltClientConfig.spyglass(), BeltClientConfig.dirtRightClickShovel()));
        }
    }

    @Override public void onInitializeClient() {
        Registry.register(
                BuiltInClientRegistries.MENU_SCREEN,
                Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "belt_menu"),
                (MenuScreens.ScreenConstructor<BeltContainer, BeltScreen>) BeltScreen::new
        );
        BeltClientConfig.load();
        // Observe placement before vanilla can consume the final BlockItem.
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.isClientSide() && player == Minecraft.getInstance().player
                    && hand == InteractionHand.MAIN_HAND) {
                ItemStack held = player.getItemInHand(hand);
                if (held.getItem() instanceof BlockItem) {
                    markBlockPlacementAttempt();
                } else if (hasNativeRightClickAction(held)
                        && !shouldUseBeltHoeForHeldCrop(Minecraft.getInstance(), held, true)) {
                    markNativeRightClickAttempt();
                }
            }
            return net.minecraft.world.InteractionResult.PASS;
        });
        BeltItemDepositClient.register();
        BeltDebugHud.register();
        enabled = BeltClientConfig.beltEnabled();
        // Optional, client-side protection: cancel the initial left-click attack
        // only for immature blocks tagged as crops. With the setting off, this
        // callback always passes through and vanilla behavior is unchanged.
        AttackEntityCallback.EVENT.register((player, world, hand, target, hitResult) -> {
            if (world.isClientSide() && player == Minecraft.getInstance().player) {
                CombatProtectionHandler.recordAttack();
            }
            return net.minecraft.world.InteractionResult.PASS;
        });
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
            if (!BeltClientConfig.protectGrowingCrops() || !world.isClientSide() || player.isSpectator())
                return net.minecraft.world.InteractionResult.PASS;
            return isImmatureCrop(world.getBlockState(pos))
                    ? net.minecraft.world.InteractionResult.FAIL
                    : net.minecraft.world.InteractionResult.PASS;
        });
        PunchyCompat.initialize();
        OPEN_BELT = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.universalutilitybelt.open_belt", InputConstants.KEY_B, CATEGORY));
        DEPOSIT_HELD = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.universalutilitybelt.deposit_held", InputConstants.KEY_G, CATEGORY));
        RADIAL_MENU = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.universalutilitybelt.radial_menu", InputConstants.KEY_R, CATEGORY));
        TOGGLE_ENABLED = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.universalutilitybelt.toggle_enabled", InputConstants.KEY_H, CATEGORY));
        RECOVER_CACHED = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.universalutilitybelt.recover_cached", InputConstants.KEY_V, CATEGORY));
        OPEN_SETTINGS = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.universalutilitybelt.open_settings", InputConstants.KEY_K, CATEGORY));
        DEBUG_WINDOW = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.universalutilitybelt.debug_window", InputConstants.KEY_F8, CATEGORY));
        VISUAL_DEBUG = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.universalutilitybelt.visual_debug", InputConstants.KEY_F7, CATEGORY));
        ClientPlayNetworking.registerGlobalReceiver(SelectHotbarSlotPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    if (context.client().player != null && payload.slot() >= 0 && payload.slot() < 9)
                        context.client().player.getInventory().setSelectedSlot(payload.slot());
                }));

        ClientPlayNetworking.registerGlobalReceiver(com.universalutilitybelt.network.StoreFromSlotResultPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    BeltItemDepositClient.recordServerDepositResult(payload.slotIndex(), payload.movedCount());
                    if (context.client().gui.screen() instanceof RadialMenuScreen radial) {
                        radial.onDepositResult(payload.containerId(), payload.slotIndex(), payload.movedCount());
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(com.universalutilitybelt.network.RecoverCachedForPickResultPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    // Recovery consumes this click. Only replay vanilla Pick Block
                    // when the server found nothing to recover.
                    if (!payload.recovered() && context.client().player != null && context.client().gui.screen() == null)
                        KeyMapping.click(KeyMappingHelper.getBoundKeyOf(context.client().options.keyPickItem));
                }));

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            for (int slot = 0; slot < 9; slot++) ClientPlayNetworking.send(new SetAutoReturnPayload(slot, BeltClientConfig.autoReturn(slot)));
            ClientPlayNetworking.send(new SetUseOptionsPayload(BeltClientConfig.beltEnabled(), BeltClientConfig.beltToolUse(), BeltClientConfig.spyglass(), BeltClientConfig.dirtRightClickShovel()));
            ClientPlayNetworking.send(new SetPermanentToolSlotPayload(BeltClientConfig.permanentToolSlotEnabled(), BeltClientConfig.permanentToolSlot()));
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Keep an inventory baseline across screen changes so E -> B -> E
            // transitions and their server corrections appear in the debug history.
            InventoryDebugTracker.tick(client);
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
                    // A manual hotbar-focus change ends the current automatic tool selection.
                    // Stop the mining selector from immediately borrowing the same tool again
                    // while attack remains held on the same block (the NeoForge behavior).
                    onHotbarFocusChanged(client);
                    ClientPlayNetworking.send(new SelectBeltSlotPayload(-1));
                }
            }
            while (OPEN_BELT.consumeClick()) {
                // Creative's cursor is client-side state. Do not carry it into a server-backed
                // belt menu, where the server cannot validate or clear the creative cursor.
                if (client.gui.screen() instanceof CreativeModeInventoryScreen creative
                        && !creative.getMenu().getCarried().isEmpty()) {
                    BeltDebugLog.add(BeltDebugLog.Level.WARNING, "Belt",
                            "Creative belt opening blocked because the cursor holds an item.");
                    continue;
                }
                ClientPlayNetworking.send(new OpenBeltPayload());
            }
            while (DEPOSIT_HELD.consumeClick()) {
                if (client.options.keyShift.isDown()) ClientPlayNetworking.send(new com.universalutilitybelt.network.DepositCursorItemPayload());
                else ClientPlayNetworking.send(new DepositHeldItemPayload());
            }
            while (RECOVER_CACHED.consumeClick()) ClientPlayNetworking.send(new RecoverCachedItemPayload());
            while (OPEN_SETTINGS.consumeClick()) client.gui.setScreen(new BeltSettingsScreen(null, findBelt(client)));
            while (VISUAL_DEBUG.consumeClick()) {
                boolean tracking = !BeltClientConfig.visualScreenTracking();
                BeltClientConfig.setVisualScreenTracking(tracking);
                ScreenVisualDebugTracker.reset();
                BeltDebugLog.add(tracking ? BeltDebugLog.Level.SUCCESS : BeltDebugLog.Level.INFO,
                        "ScreenTrace", tracking ? "Visual inventory screen tracking enabled." : "Visual inventory screen tracking disabled.");
            }
            while (DEBUG_WINDOW.consumeClick()) {
                if (client.gui.screen() instanceof BeltDebugScreen debug) {
                    client.gui.setScreen(debug.parent());
                } else if (client.player != null) {
                    client.gui.setScreen(new BeltDebugScreen(client.gui.screen()));
                }
            }
            while (RADIAL_MENU.consumeClick()) {
                if (client.player != null && findBelt(client) != null) {
                    client.gui.setScreen(new RadialMenuScreen(findBelt(client)));
                }
            }
            while (TOGGLE_ENABLED.consumeClick()) {
                setBeltEnabled(!enabled);
                if (client.player != null)
                    client.player.sendOverlayMessage(Component.translatable(enabled ? "mode.universalutilitybelt.enabled" : "mode.universalutilitybelt.disabled"));
            }
            tickBeltToolUse(client);
            tickBeltSpyglass(client);
            if (enabled) tickAutomatic(client);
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

        if (!enabled) {
            pendingToolUseSlot = -1;
            pendingToolUseExpectedItem = null;
            pendingToolUseBorrowed = false;
            pendingToolUseInteractionSent = false;
            return;
        }

        boolean held = client.options.keyUse.isDown();
        if (PlacementLatch.placed) {
            pendingToolUseSlot = -1;
            pendingToolUseExpectedItem = null;
            pendingToolUseBorrowed = false;
            pendingToolUseInteractionSent = false;
            return;
        }
        ItemStack heldStack = client.player.getMainHandItem();

        // Right-clicking a container is an interaction, not a request to borrow its mining tool.
        // Chests are axe-mineable, so without this guard the tool-use helper can pull an axe
        // out of the belt just to open the chest, then repeat that borrow after a hotbar change.
        if (!held) { lastIgnoredRightClickTarget = null; lastNativeRightClickLogged = false; }
        if (isMenuProviderBlockTarget(client) || isToggleInteractionBlockTarget(client)) {
            if (held && client.hitResult instanceof BlockHitResult hit
                    && hit.getType() == HitResult.Type.BLOCK) {
                BlockPos target = hit.getBlockPos();
                if (!target.equals(lastIgnoredRightClickTarget)) {
                    BlockState targetState = client.level.getBlockState(target);
                    BeltDebugLog.add(BeltDebugLog.Level.INFO, "ToolUse",
                            "RIGHT_CLICK_TARGET block=" + targetState.getBlock().getDescriptionId()
                                    + " pos=" + target + " decision=VANILLA_PASSTHROUGH reason=interactive_block");
                }
                lastIgnoredRightClickTarget = target.immutable();
            }
            pendingToolUseSlot = -1;
            pendingToolUseExpectedItem = null;
            pendingToolUseBorrowed = false;
            pendingToolUseInteractionSent = false;
            pendingToolUseTicks = 0;
            return;
        }

        // Never swap in a belt tool when the held item owns right-click.
        // This check must happen client-side before borrowing the belt shears:
        // otherwise the server sees the borrowed shears instead of the bucket.
        // Include buckets explicitly because empty and filled buckets have no
        // sustained use animation, and protect all other native-use items too.
        boolean usingItem = client.player.isUsingItem();
        boolean nativeRightClickAction = hasNativeRightClickAction(heldStack)
                && !shouldUseBeltHoeForHeldCrop(client, heldStack, held);
        if (usingItem || nativeRightClickAction) {
            if (held && !usingItem && nativeRightClickAction && !lastNativeRightClickLogged) {
                BeltDebugLog.add(BeltDebugLog.Level.INFO, "ToolUse",
                        "NATIVE_HANDLER decision=VANILLA_PASSTHROUGH reason=native_item_action item="
                                + heldStack.getHoverName().getString());
                lastNativeRightClickLogged = true;
            }
            pendingToolUseSlot = -1;
            pendingToolUseExpectedItem = null;
            pendingToolUseBorrowed = false;
            pendingToolUseInteractionSent = false;
            return;
        }

        // A normal block/item placement always takes priority over belt hoeing.
        // CropBlock items are the exception: seeds aimed at untilled soil must
        // still allow the belt hoe to be borrowed before the seed is planted.
        if (held && client.hitResult instanceof BlockHitResult blockHit
                && blockHit.getType() == HitResult.Type.BLOCK
                && shouldPreserveHeldBlockItem(client.player, client.level, blockHit, heldStack)) {
            // While a BlockItem remains in hand, let vanilla own the click. If a
            // successful placement consumes it, PlacementLatch protects this press.
            pendingToolUseSlot = -1;
            pendingToolUseExpectedItem = null;
            pendingToolUseBorrowed = false;
            pendingToolUseInteractionSent = false;
            return;
        }

// A belt tool swap is asynchronous. Keep the original right-click
        // pending even if the player has already released the mouse button,
        // then perform the interaction as soon as the borrowed tool arrives.
        if (pendingToolUseSlot >= 0) {
            // A rejected/failed server borrow must not permanently swallow
            // future right-clicks. Give the inventory swap 20 client ticks.
            if (++pendingToolUseTicks > 20) {
                pendingToolUseSlot = -1;
                pendingToolUseExpectedItem = null;
                pendingToolUseBorrowed = false;
                pendingToolUseInteractionSent = false;
                pendingToolUseTicks = 0;
                return;
            }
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
                    // The click has now been replayed with the borrowed tool.
                    // Clear the pending state so the next right-click can start
                    // a fresh borrow/use cycle instead of being swallowed.
                    if (pendingToolUseInteractionSent) {
                        pendingToolUseSlot = -1;
                        pendingToolUseTicks = 0;
                        pendingToolUseExpectedItem = null;
                        pendingToolUseBorrowed = false;
                        pendingToolUseInteractionSent = false;
                    }
                }
            }
            return;
        }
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

        // Reuse the permanent slot's existing tool before requesting another one.
        if (BeltClientConfig.permanentToolSlotEnabled()) {
            int previousSlot = client.player.getInventory().getSelectedSlot();
            int reservedSlot = BeltClientConfig.permanentToolSlot();
            if (previousSlot != reservedSlot) {
                client.player.getInventory().setSelectedSlot(reservedSlot);
                if (isCurrentHandToolForTarget(client)) return;
                client.player.getInventory().setSelectedSlot(previousSlot);
            }
        }
        // Only leave the interaction to vanilla when the held tool matches the
        // action selected for this target. A hoe left in hand must not override
        // Shovel/Path mode (and vice versa) after the player changes the toggle.
        if (isCurrentHandToolForTarget(client)) return;

        BeltInventory belt = findBelt(client);
        int slot = findRightClickTool(belt, client);
        if (slot < 0) return;

        pendingToolUseSlot = slot;
        pendingToolUseTicks = 0;
        pendingToolUseExpectedItem = belt.getItem(slot).getItem();
        pendingToolUseBorrowed = false;
        pendingToolUseInteractionSent = false;
        ClientPlayNetworking.send(new ToggleActiveBeltSlotPayload(slot, false, BeltClientConfig.permanentToolSlotEnabled()));
    }

    /** True when right-clicking this block opens or is handled by a container/menu. */
    private static boolean isMenuProviderBlockTarget(Minecraft client) {
        if (client.level == null || !(client.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return false;
        var pos = hit.getBlockPos();
        return client.level.getBlockEntity(pos) instanceof net.minecraft.world.MenuProvider
                || client.level.getBlockState(pos).getBlock() instanceof net.minecraft.world.MenuProvider;
    }

    /** Blocks with an ordinary right-click toggle/use must never trigger mining-tool borrowing. */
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

    private static boolean shouldPreserveHeldBlockItem(net.minecraft.world.entity.player.Player player,
                                                           net.minecraft.world.level.Level level,
                                                           BlockHitResult hit, ItemStack heldStack) {
        // A held BlockItem owns right-click while the player is trying to place
        // blocks. Do not predict placement with BlockPlaceContext here: its
        // simulated result can differ from the actual vanilla placement path,
        // allowing the belt selector to swap in a hoe/shovel during placement.
        // Carrots and potatoes intentionally yield to the belt hoe on a valid tilling target.
        if (shouldUseBeltHoeForHeldCrop(Minecraft.getInstance(), heldStack, true)) return false;
        return heldStack.getItem() instanceof BlockItem;
    }

    private static boolean isRightClickProjectile(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(Items.EGG) || stack.is(Items.SNOWBALL)
                || stack.is(Items.ENDER_PEARL) || stack.is(Items.EXPERIENCE_BOTTLE)
                || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION));
    }

    private static boolean hasNativeRightClickAction(ItemStack stack) {
        return !stack.isEmpty() && (stack.getUseAnimation() != net.minecraft.world.item.ItemUseAnimation.NONE
                || stack.getItem() instanceof BucketItem                || stack.is(Items.MILK_BUCKET) || stack.is(Items.POWDER_SNOW_BUCKET)
                || isRightClickProjectile(stack)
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

    // Carrots and potatoes are both edible and plantable. Keep their normal
    // eating behavior when looking into air, but let the belt hoe take over
    // when the player deliberately right-clicks a valid tilling target.
    private static boolean shouldUseBeltHoeForHeldCrop(Minecraft client, ItemStack stack, boolean useHeld) {
        if (!useHeld || stack.isEmpty() || BeltClientConfig.dirtRightClickShovel()
                || !(stack.is(Items.CARROT) || stack.is(Items.POTATO))
                || !(client.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            return false;
        }
        return isHoeTarget(client.level.getBlockState(hit.getBlockPos()), client, hit);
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
            return state.getBlock() instanceof BrushableBlock && hand.is(Items.BRUSH);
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
                if (tool.is(ItemTags.AXES)
                        && (state.is(BlockTags.LOGS) || state.is(BlockTags.MINEABLE_WITH_AXE))) return i;
                if (tool.is(Items.BRUSH) && state.getBlock() instanceof BrushableBlock) return i;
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

        if (!enabled) {
            spyglassHoldTicks = 0;
            lastProjectileItem = null;
            lastProjectileCount = -1;
            projectileQuietTicks = 0;
            projectileWasConsumed = false;
            if (pendingSpyglassSlot >= 0) {
                if (client.player.isUsingItem() && mainHand.is(Items.SPYGLASS)) {
                    spyglassUseStarted = true;
                    return;
                }
                if (mainHand.is(Items.SPYGLASS)) {
                    ClientPlayNetworking.send(new ToggleActiveBeltSlotPayload(pendingSpyglassSlot, false));
                }
                pendingSpyglassSlot = -1;
                spyglassUseStarted = false;
            }
            return;
        }

        if (!held) {
            spyglassHoldTicks = 0;
            lastProjectileItem = null;
            lastProjectileCount = -1;
            projectileQuietTicks = 0;
            projectileWasConsumed = false;
            if (pendingSpyglassSlot >= 0) {
                if (client.player.isUsingItem() && mainHand.is(Items.SPYGLASS)) {
                    spyglassUseStarted = true;
                    return;
                }
                if (mainHand.is(Items.SPYGLASS)) {
                    ClientPlayNetworking.send(new ToggleActiveBeltSlotPayload(pendingSpyglassSlot, false));
                }
                pendingSpyglassSlot = -1;
                spyglassUseStarted = false;
            }
            return;
        }

        if (!BeltClientConfig.spyglass()) {
            spyglassHoldTicks = 0;
            lastProjectileItem = null;
            lastProjectileCount = -1;
            projectileQuietTicks = 0;
            projectileWasConsumed = false;
            // Turning off only the spyglass feature must also clean up a
            // borrowed spyglass. If it is currently in use, let vanilla finish
            // the zoom first and return it on the next tick.
            if (pendingSpyglassSlot >= 0) {
                if (client.player.isUsingItem() && mainHand.is(Items.SPYGLASS)) {
                    spyglassUseStarted = true;
                    return;
                }
                if (mainHand.is(Items.SPYGLASS)) {
                    ClientPlayNetworking.send(new ToggleActiveBeltSlotPayload(pendingSpyglassSlot, false));
                }
                pendingSpyglassSlot = -1;
                spyglassUseStarted = false;
            }
            return;
        }

        // Track actual projectile consumption before checking the crosshair.
        // Each throw resets the quiet timer, so the spyglass cannot replace
        // the held projectile until the configured delay has passed after the
        // most recent item was thrown.
        boolean holdingProjectile = isRightClickProjectile(mainHand);
        if (holdingProjectile) {
            Item projectileItem = mainHand.getItem();
            int projectileCount = mainHand.getCount();
            if (projectileItem != lastProjectileItem) {
                // Establish a baseline first. Merely holding eggs/snowballs
                // must not start the quiet timer before the first throw.
                lastProjectileItem = projectileItem;
                lastProjectileCount = projectileCount;
                projectileQuietTicks = 0;
                projectileWasConsumed = false;
            } else if (projectileCount != lastProjectileCount) {
                // A changed stack count is an actual throw. Restart the
                // quiet period every time another projectile is consumed.
                lastProjectileCount = projectileCount;
                projectileQuietTicks = 0;
                projectileWasConsumed = true;
            }
        } else if (lastProjectileItem != null && lastProjectileCount > 0) {
            // The final projectile may consume the whole stack, leaving an
            // empty hand instead of a zero-count projectile stack.
            projectileWasConsumed = true;
        }

        // Never borrow the spyglass while the crosshair is on a block or
        // entity. This leaves block placement, block menus, animal interactions,
        // and other targeted right-click actions entirely to vanilla.
        if (client.hitResult == null || client.hitResult.getType() != HitResult.Type.MISS) {
            spyglassHoldTicks = 0;
            return;
        }

        // Wait for a full configured delay with no further projectile
        // consumption. This is separate from the normal spyglass hold timer:
        // it starts only after the last egg/snowball/etc. has been thrown.
        if (holdingProjectile || lastProjectileItem != null) {
            // Do not start counting until at least one projectile has actually
            // been thrown. After a throw, require a full quiet second (or the
            // configured delay if it is longer) so rapid repeated throws are
            // not mistaken for the end of the sequence.
            if (!projectileWasConsumed) {
                spyglassHoldTicks = 0;
                return;
            }
            projectileQuietTicks++;
            int quietThreshold = Math.max(BeltClientConfig.spyglassDelayTicks(), MIN_PROJECTILE_QUIET_TICKS);
            if (projectileQuietTicks < quietThreshold) {
                spyglassHoldTicks = 0;
                return;
            }
            spyglassHoldTicks = BeltClientConfig.spyglassDelayTicks();
            lastProjectileItem = null;
            lastProjectileCount = -1;
            projectileQuietTicks = 0;
            projectileWasConsumed = false;
        }

        // Items with a sustained use animation (eating, blocking, drawing a
        // bow, etc.) keep priority until vanilla finishes using them.
        if (client.player.isUsingItem() && !mainHand.is(Items.SPYGLASS)) {
            spyglassHoldTicks = 0;
            return;
        }

        // Mining and belt-tool actions always take priority.
        if (client.options.keyAttack.isDown() || pendingToolUseSlot >= 0) {
            spyglassHoldTicks = 0;
            return;
        }

        spyglassHoldTicks++;
        if (spyglassHoldTicks < BeltClientConfig.spyglassDelayTicks()) return;

        if (client.player.isUsingItem() && mainHand.is(Items.SPYGLASS)) {
            spyglassUseStarted = true;
            return;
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

    /** Stop a pending automatic tool swap from reclaiming a tool after manual hotbar navigation. */
    private static void onHotbarFocusChanged(Minecraft client) {
        CombatProtectionHandler.manualOverride();
        combatSelectionBlockedLogged = false;
        automaticSelectionPending = false;
        automaticSelectionRetryTicks = 0;
        autoCooldown = 0;
        if (client != null && client.options.keyAttack.isDown()
                && client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            lastTarget = hit.getBlockPos();
        } else {
            lastTarget = null;
        }
    }

    private static void tickAutomatic(Minecraft client) {
        if (client.player == null || client.level == null) {
            CombatProtectionHandler.reset();
            return;
        }

        // Keep the currently used weapon in hand during combat, including brief
        // crosshair movements away from the target between repeated attacks.
        if (CombatProtectionHandler.shouldProtectHeldItem(client)) {
            if (!combatSelectionBlockedLogged) {
                BeltDebugLog.add(BeltDebugLog.Level.INFO, "Combat",
                        "AUTO_SELECTION_BLOCKED_COMBAT; held=" + client.player.getMainHandItem().getHoverName().getString());
                combatSelectionBlockedLogged = true;
            }
            return;
        }
        combatSelectionBlockedLogged = false;

        // Do not auto-switch mining tools while another item is being used.
        if (client.player.isUsingItem()) return;

        // Detect an actual crop break at the position we were attacking.
        // Merely looking away from an intact crop must not start the delay.
        if (lastAttackedCropPos != null
                && !(client.level.getBlockState(lastAttackedCropPos).getBlock() instanceof CropBlock)) {
            cropHarvestDelayTicks = 12;
            lastAttackedCropPos = null;
        }

        // Wait until the player actually holds the mine/attack control.
        // Looking at a block alone must never switch the selected tool.
        if (!client.options.keyAttack.isDown()) {
            lastTarget = null;
            automaticSelectionPending = false;
            automaticSelectionRetryTicks = 0;
            return;
        }

        // Briefly suppress tool changes after a crop has actually been broken.
        // Keep the current target latched during the delay so it cannot select
        // a tool for the block behind the harvested crop.
        if (cropHarvestDelayTicks > 0) {
            cropHarvestDelayTicks--;
            automaticSelectionPending = false;
            automaticSelectionRetryTicks = 0;
            if (cropHarvestDelayTicks > 0) {
                lastTarget = client.hitResult instanceof BlockHitResult currentHit
                        && currentHit.getType() == HitResult.Type.BLOCK
                        ? currentHit.getBlockPos() : null;
                if (autoCooldown > 0) autoCooldown--;
                return;
            }
            lastTarget = null;
        }

        if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            lastTarget = null;
            automaticSelectionPending = false;
            automaticSelectionRetryTicks = 0;
            return;
        }

        BlockPos targetPos = hit.getBlockPos();
        BlockState state = client.level.getBlockState(targetPos);
        if (state.getBlock() instanceof CropBlock) {
            lastAttackedCropPos = targetPos.immutable();
        }

        if (autoCooldown > 0) { autoCooldown--; return; }
        if (targetPos.equals(lastTarget)) {
            if (!automaticSelectionPending) return;
            // Selection/swap packets can be rejected when inventory state
            // changes between client prediction and server handling. Retry
            // periodically; a successful swap is detected by the normal
            // suitable-held-tool check before another packet is sent.
            if (++automaticSelectionRetryTicks < 20) return;
            automaticSelectionRetryTicks = 0;
            automaticSelectionPending = false;
            lastTarget = null;
        } else {
            automaticSelectionPending = false;
            automaticSelectionRetryTicks = 0;
            lastTarget = targetPos;
        }

        Inventory playerInventory = client.player.getInventory();
        int selectedSlot = BeltClientConfig.permanentToolSlotEnabled()
                ? BeltClientConfig.permanentToolSlot() : playerInventory.getSelectedSlot();
        ItemStack held = playerInventory.getItem(selectedSlot);

        // Return an unsuitable automatic loan first. The next tick evaluates the restored hand normally.
        if (isBorrowedBeltStack(held) && !isSuitableTool(held, state)) {
            ClientPlayNetworking.send(new SelectBeltSlotPayload(-2));
            automaticSelectionPending = true;
            automaticSelectionRetryTicks = 0;
            autoCooldown = 2;
            return;
        }

        // Move a tool already in another hotbar slot into the working slot first
        // when that slot is empty. This preserves the user's normal tool instead
        // of leaving it stranded while the belt supplies the next tool.
        if (held.isEmpty()) {
            for (int slot = 0; slot < 9; slot++) {
                if (slot == selectedSlot) continue;
                ItemStack candidate = playerInventory.getItem(slot);
                if (isSuitableTool(candidate, state) && !isBorrowedBeltStack(candidate)) {
                    // Keep the selected slot as the one working slot. Move an
                    // ordinary hotbar tool into it rather than changing the
                    // player's selection to a different hotbar position.
                    ClientPlayNetworking.send(new SwapHotbarToolPayload(slot));
                    automaticSelectionPending = true;
                    automaticSelectionRetryTicks = 0;
                    autoCooldown = 8;
                    return;
                }
            }
        }

        // The belt is the source of truth for automatic tool changes. Always ask
        // for a matching belt tool before scanning the rest of the inventory.
        // The server knows whether this replaces an existing borrowed tool, so
        // the client does not need to rely on a synchronized tracking marker.
        BeltInventory belt = findBelt(client);
        int best = belt == null ? -1 : findBestTool(belt, state, client);
        if (best >= 0) {
            ItemStack beltCandidate = belt.getItem(best);
            // Don't replace a suitable tool already in hand unless the belt
            // offers a meaningfully faster option. This comparison uses the
            // same Efficiency-adjusted speed calculation as belt ranking.
            if (isSuitableTool(held, state)
                    && getEffectiveDestroySpeed(held, state, client)
                    >= getEffectiveDestroySpeed(beltCandidate, state, client) * 0.95F) {
                if (BeltClientConfig.permanentToolSlotEnabled()
                        && playerInventory.getSelectedSlot() != selectedSlot) playerInventory.setSelectedSlot(selectedSlot);
                return;
            }
            ClientPlayNetworking.send(new SelectBeltSlotPayload(best));
            automaticSelectionPending = true;
            automaticSelectionRetryTicks = 0;
            autoCooldown = 8;
            return;
        }
        // A suitable held tool remains the fallback when the belt has no match.
        if (isSuitableTool(held, state)) {
            if (BeltClientConfig.permanentToolSlotEnabled()
                    && playerInventory.getSelectedSlot() != selectedSlot) playerInventory.setSelectedSlot(selectedSlot);
            return;
        }

        // If the belt has no matching tool, fall back to the player's inventory.
        // Prefer a suitable tool already in the hotbar.
        {
            for (int slot = 0; slot < 9; slot++) {
                if (slot == selectedSlot) continue;
                ItemStack candidate = playerInventory.getItem(slot);
                if (isSuitableTool(candidate, state) && !isBorrowedBeltStack(candidate)) {
                    // In normal mode, a suitable tool in another hotbar slot
                    // can be moved into the selected working slot.
                    ClientPlayNetworking.send(new SwapHotbarToolPayload(slot));
                    automaticSelectionPending = true;
                    automaticSelectionRetryTicks = 0;
                    autoCooldown = 8;
                    return;                }
            }
        }

        // If the suitable tool is in the main inventory, swap it into
        // the currently selected hotbar slot before reaching for the belt.
        // This preserves the displaced stack in the tool's original slot.
        // Main inventory occupies slots 9-35; 36+ are armor/offhand.
        for (int slot = 9; slot < 36; slot++) {
            ItemStack candidate = playerInventory.getItem(slot);
            if (isBorrowedBeltItem(candidate)) continue;
            if (isSuitableTool(candidate, state)) {
                ClientPlayNetworking.send(new SwapInventoryToolPayload(slot));
                automaticSelectionPending = true;
                automaticSelectionRetryTicks = 0;
                autoCooldown = 8;
                return;
            }
        }

    }

    /** Borrowed stacks are tracked by the server; don't move them with a plain inventory swap. */
    private static boolean isBorrowedBeltStack(ItemStack stack) {
        if (stack.isEmpty()) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && !data.copyTag()
                .getString("universalutilitybelt_borrowed_id").orElse("").isEmpty();
    }

    private static boolean isBorrowedBeltItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && !data.copyTag()
                .getString("universalutilitybelt_borrowed_id").orElse("").isEmpty();
    }

    private static boolean isSuitableTool(ItemStack stack, BlockState state) {
        if (stack.isEmpty()) return false;

        // Crop blocks are a deliberate exception to their vanilla mining tags:
        // mature crops are harvested with hoes, and growing crops must never
        // cause the automatic selector to pull out a shovel. Treat every crop
        // growth stage as a hoe target so a shovel can never be selected here.
        if (state.getBlock() instanceof CropBlock) return stack.is(ItemTags.HOES);

        // isCorrectToolForDrops alone is too broad for blocks that do not
        // require a specific tool to drop themselves (for example, sand).
        // It can report an unrelated pickaxe as suitable for sand, causing
        // the permanent slot to borrow it instead of the belt shovel.
        // Match the tool category to the block's mineable tag explicitly.
        // Category matching prevents unrelated tools (for example, a pickaxe
        // for sand) from being selected. The vanilla correctness check then
        // enforces required mining tier (for example, diamond for obsidian).
        if (state.is(BlockTags.MINEABLE_WITH_AXE) && stack.is(ItemTags.AXES))
            return stack.isCorrectToolForDrops(state);
        if (state.is(BlockTags.MINEABLE_WITH_PICKAXE) && stack.is(ItemTags.PICKAXES))
            return stack.isCorrectToolForDrops(state);
        if (state.is(BlockTags.MINEABLE_WITH_SHOVEL) && stack.is(ItemTags.SHOVELS))
            return stack.isCorrectToolForDrops(state);
        if (state.is(BlockTags.MINEABLE_WITH_HOE) && stack.is(ItemTags.HOES))
            return stack.isCorrectToolForDrops(state);
        return stack.is(net.minecraft.world.item.Items.SHEARS)
                && (state.is(BlockTags.LEAVES) || state.is(BlockTags.WOOL)
                    || state.is(net.minecraft.world.level.block.Blocks.COBWEB));
    }

    /**
     * Select the fastest suitable tool using Minecraft's Efficiency mining-speed
     * bonus. Efficiency adds level^2 + 1 when the tool's base destroy speed is
     * greater than 1, matching vanilla's block-breaking speed calculation.
     * When tools are within 5% of the fastest speed, prefer remaining durability.
     */
    public static int findBestTool(BeltInventory belt, BlockState state, Minecraft client) {
        if (belt == null || state == null || client == null || client.level == null) return -1;

        var efficiency = client.level.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.EFFICIENCY);

        float fastestSpeed = 0.0F;
        for (int i = 0; i < belt.getContainerSize(); i++) {
            ItemStack candidate = belt.getItem(i);
            if (!isSuitableTool(candidate, state)) continue;
            fastestSpeed = Math.max(fastestSpeed,
                    getEffectiveDestroySpeed(candidate, state, efficiency));
        }
        if (fastestSpeed <= 0.0F) return -1;

        float comparableSpeedFloor = fastestSpeed * 0.95F;
        int bestSlot = -1;
        float bestDurability = -1.0F;

        for (int i = 0; i < belt.getContainerSize(); i++) {
            ItemStack candidate = belt.getItem(i);
            if (!isSuitableTool(candidate, state)) continue;

            float speed = getEffectiveDestroySpeed(candidate, state, efficiency);
            if (speed < comparableSpeedFloor) continue;

            float durability = getRemainingDurability(candidate);
            if (bestSlot < 0 || durability > bestDurability) {
                bestSlot = i;
                bestDurability = durability;
            }
        }
        return bestSlot;
    }

    private static float getEffectiveDestroySpeed(ItemStack stack, BlockState state, Minecraft client) {
        if (client == null || client.level == null) return stack.getDestroySpeed(state);
        var efficiency = client.level.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.EFFICIENCY);
        return getEffectiveDestroySpeed(stack, state, efficiency);
    }

    private static float getEffectiveDestroySpeed(
            ItemStack stack,
            BlockState state,
            net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> efficiency) {
        float speed = stack.getDestroySpeed(state);
        int level = EnchantmentHelper.getItemEnchantmentLevel(efficiency, stack);
        if (speed > 1.0F && level > 0) {
            speed += level * level + 1;
        }
        return speed;
    }

    /** Non-damageable tools are treated as having full durability. */
    private static float getRemainingDurability(ItemStack stack) {
        int maxDamage = stack.getMaxDamage();
        if (maxDamage <= 0) return 1.0F;
        return Math.max(0.0F, (float) (maxDamage - stack.getDamageValue()) / maxDamage);
    }}
