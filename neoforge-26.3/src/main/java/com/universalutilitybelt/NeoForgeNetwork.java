package com.universalutilitybelt;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Loader-specific payload routing and per-player runtime preferences. */
public final class NeoForgeNetwork {
    private NeoForgeNetwork() {}

    private record ClientOptions(boolean beltToolUse, boolean spyglass, boolean dirtRightClickShovel) {}
    private record PermanentSlot(boolean enabled, int slot) {}

    private static final Map<UUID, Boolean> POWER = new ConcurrentHashMap<>();
    private static final Map<UUID, boolean[]> AUTO_RETURN = new ConcurrentHashMap<>();
    private static final Map<UUID, ClientOptions> CLIENT_OPTIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, PermanentSlot> PERMANENT_SLOT = new ConcurrentHashMap<>();

    public static boolean isPowerEnabled(ServerPlayer player) {
        return POWER.getOrDefault(player.getUUID(), true);
    }

    public static boolean isBeltToolUseEnabled(ServerPlayer player) {
        return CLIENT_OPTIONS.getOrDefault(player.getUUID(), new ClientOptions(true, true, false)).beltToolUse();
    }

    public static boolean isSpyglassEnabled(ServerPlayer player) {
        return CLIENT_OPTIONS.getOrDefault(player.getUUID(), new ClientOptions(true, true, false)).spyglass();
    }

    public static boolean useDirtShovel(ServerPlayer player) {
        return CLIENT_OPTIONS.getOrDefault(player.getUUID(), new ClientOptions(true, true, false)).dirtRightClickShovel();
    }

    public static boolean autoReturnEnabled(ServerPlayer player, int beltSlot) {
        boolean[] slots = AUTO_RETURN.get(player.getUUID());
        return isPowerEnabled(player) && (slots == null || beltSlot < 0 || beltSlot >= 9 || slots[beltSlot]);
    }

    public static boolean permanentSlotEnabled(ServerPlayer player) {
        return PERMANENT_SLOT.getOrDefault(player.getUUID(), new PermanentSlot(false, 8)).enabled();
    }

    public static int permanentSlotIndex(ServerPlayer player) {
        return PERMANENT_SLOT.getOrDefault(player.getUUID(), new PermanentSlot(false, 8)).slot();
    }

    public static void storePermanentSlot(ServerPlayer player, boolean enabled, int slot) {
        PERMANENT_SLOT.put(player.getUUID(), new PermanentSlot(enabled, Math.max(0, Math.min(8, slot))));
    }

    public static void selectHotbarSlot(ServerPlayer player, int slot) {
        player.getInventory().setSelectedSlot(slot);
        PacketDistributor.sendToPlayer(player, new NeoForgeSelectHotbarSlotPayload(slot));
    }

    public static void returnBorrowedOnExit(ServerPlayer player) {
        NeoForgeBorrowedToolManager.returnAll(player);
        POWER.remove(player.getUUID());
        AUTO_RETURN.remove(player.getUUID());
        CLIENT_OPTIONS.remove(player.getUUID());
        PERMANENT_SLOT.remove(player.getUUID());
    }

    public static void returnAllOnShutdown(net.minecraft.server.MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) returnBorrowedOnExit(player);
    }

    private static void depositCursorItem(ServerPlayer player) {
        ItemStack carried = player.containerMenu.getCarried();
        NeoForgeBorrowedToolManager.clearOrphanedBorrowedTracking(player, carried);
        if (carried.isEmpty() || carried.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) return;
        if (NeoForgeBorrowedToolManager.isBorrowedToolStack(carried)) {
            if (!NeoForgeBorrowedToolManager.returnBorrowedCursor(player, carried)) {
                player.sendSystemMessage(Component.literal(
                        "This borrowed tool has no active return record."), true);
            }
            return;
        }
        ItemStack beltStack = NeoForgeBeltMenu.findBeltStack(player);
        if (beltStack.isEmpty()) return;
        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(beltStack, player);
        // Validate the allow/deny rules before merging into an existing stack.
        if (!belt.canAccept(carried)) return;
        for (int slot = 0; slot < belt.getContainerSize() && !carried.isEmpty(); slot++) {
            ItemStack existing = belt.getItem(slot);
            if (!existing.isEmpty()) {
                if (!ItemStack.isSameItemSameComponents(existing, carried)) continue;
                int moved = Math.min(carried.getCount(), Math.min(belt.getMaxStackSize(), existing.getMaxStackSize()) - existing.getCount());
                if (moved <= 0) continue;
                existing.grow(moved);
                carried.shrink(moved);
                belt.setItem(slot, existing);
            } else if (belt.canPlaceItem(slot, carried)) {
                int moved = Math.min(carried.getCount(), Math.min(belt.getMaxStackSize(), carried.getMaxStackSize()));
                ItemStack inserted = carried.copy();
                inserted.setCount(moved);
                belt.setItem(slot, inserted);
                carried.shrink(moved);
            }
        }
        player.containerMenu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(NeoForgeSelectHotbarSlotPayload.TYPE, NeoForgeSelectHotbarSlotPayload.CODEC);
        registrar.playToClient(NeoForgeDepositResultPayload.TYPE, NeoForgeDepositResultPayload.CODEC);
        registrar.playToClient(NeoForgeDepositResultPayload.TYPE, NeoForgeDepositResultPayload.CODEC);
        registrar.playToServer(NeoForgeDepositCursorItemPayload.TYPE, NeoForgeDepositCursorItemPayload.CODEC,
                (payload, context) -> { if (context.player() instanceof ServerPlayer player) depositCursorItem(player); });
        registrar.playToClient(NeoForgeRecoverCachedForPickResultPayload.TYPE, NeoForgeRecoverCachedForPickResultPayload.CODEC);
        registrar.playToServer(NeoForgeOpenBeltPayload.TYPE, NeoForgeOpenBeltPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) openBelt(player);
                });
        registrar.playToServer(NeoForgeDepositHeldPayload.TYPE, NeoForgeDepositHeldPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) NeoForgeBorrowedToolManager.depositHeld(player);
                });
        registrar.playToServer(NeoForgeSwapBeltSlotPayload.TYPE, NeoForgeSwapBeltSlotPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player)
                        NeoForgeBorrowedToolManager.swapBeltSlot(player, payload.slot());
                });
        registrar.playToServer(NeoForgeDepositOntoBeltPayload.TYPE, NeoForgeDepositOntoBeltPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player
                            && player.containerMenu.containerId == payload.containerId()) {
                        NeoForgeBorrowedToolManager.depositCursorOntoBeltSlot(
                                player, payload.menuSlot(), payload.all());
                    }
                });
        registrar.playToServer(NeoForgeDepositToBeltSlotPayload.TYPE, NeoForgeDepositToBeltSlotPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        boolean success = NeoForgeBorrowedToolManager.depositToBeltSlot(player, payload.slot());
                        PacketDistributor.sendToPlayer(player, new NeoForgeDepositResultPayload(player.containerMenu.containerId, payload.slot(), success));
                    }
                });
        registrar.playToServer(NeoForgeSelectBeltSlotPayload.TYPE, NeoForgeSelectBeltSlotPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        if (payload.slot() < 0) NeoForgeBorrowedToolManager.tick(player);
                        else NeoForgeBorrowedToolManager.toggle(player, payload.slot(), false, true);
                    }
                });
        registrar.playToServer(NeoForgeToggleBeltSlotPayload.TYPE, NeoForgeToggleBeltSlotPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player)
                        NeoForgeBorrowedToolManager.toggle(player, payload.slot(), payload.takeWholeStack(), payload.automaticToolSelection());
                });
        registrar.playToServer(NeoForgeReturnAutomaticToolsPayload.TYPE, NeoForgeReturnAutomaticToolsPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player)
                        NeoForgeBorrowedToolManager.returnAutomaticTools(player);
                });
        registrar.playToServer(NeoForgeReturnBorrowedPayload.TYPE, NeoForgeReturnBorrowedPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player)
                        NeoForgeBorrowedToolManager.returnBorrowed(player, payload.force());
                });
        registrar.playToServer(NeoForgeSwapInventoryToolPayload.TYPE, NeoForgeSwapInventoryToolPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player)
                        NeoForgeBorrowedToolManager.swapInventory(player, payload.slot());
                });
        registrar.playToServer(NeoForgeSwapHotbarToolPayload.TYPE, NeoForgeSwapHotbarToolPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player)
                        NeoForgeBorrowedToolManager.swapHotbar(player, payload.slot());
                });
        registrar.playToServer(NeoForgeRecoverCachedForPickPayload.TYPE, NeoForgeRecoverCachedForPickPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        NeoForgeBorrowedToolManager.recoverCached(player);
                        PacketDistributor.sendToPlayer(player, new NeoForgeRecoverCachedForPickResultPayload());
                    }
                });
        registrar.playToServer(NeoForgeRecoverCachedItemPayload.TYPE, NeoForgeRecoverCachedItemPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) NeoForgeBorrowedToolManager.recoverCached(player);
                });
        registrar.playToServer(NeoForgeClientOptionsPayload.TYPE, NeoForgeClientOptionsPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        ClientOptions previous = CLIENT_OPTIONS.put(player.getUUID(),
                                new ClientOptions(payload.beltToolUse(), payload.spyglass(), payload.dirtRightClickShovel()));
                        if (previous != null && !previous.beltToolUse() && payload.beltToolUse())
                            NeoForgeBorrowedToolManager.returnBorrowedOnHotbarFocusChange(player);
                    }
                });
        registrar.playToServer(NeoForgeAutoReturnPayload.TYPE, NeoForgeAutoReturnPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player && payload.slot() >= 0 && payload.slot() < 9) {
                        boolean[] slots = AUTO_RETURN.computeIfAbsent(player.getUUID(),
                                id -> new boolean[]{true, true, true, true, true, true, true, true, true});
                        slots[payload.slot()] = payload.enabled();
                    }
                });
        registrar.playToServer(NeoForgePermanentSlotPayload.TYPE, NeoForgePermanentSlotPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player)
                        NeoForgeBorrowedToolManager.configurePermanentSlot(player, payload.enabled(), payload.slot());
                });
        registrar.playToServer(NeoForgeTogglePowerPayload.TYPE, NeoForgeTogglePowerPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) POWER.put(player.getUUID(), payload.enabled());
                });
    }

    public static void tick(ServerPlayer player) {
        NeoForgeBorrowedToolManager.tick(player);
    }

    private static void openBelt(ServerPlayer player) {
        ItemStack belt = NeoForgeBeltMenu.findBeltStack(player);
        if (belt.isEmpty()) return;
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, p) -> new NeoForgeBeltMenu(id, inventory, belt),
                Component.translatable("container.universalutilitybelt.belt")));
    }
}
