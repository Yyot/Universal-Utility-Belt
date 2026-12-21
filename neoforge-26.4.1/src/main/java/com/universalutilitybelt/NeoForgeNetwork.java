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

    private static boolean isBorrowedStack(ItemStack stack) {
        if (stack.isEmpty()) return false;
        var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return data != null && !data.copyTag().getString("universalutilitybelt_borrowed_id").orElse("").isEmpty();
    }

    /** Server-authoritative click handling for the inventory-screen pouch rail. */
    private static void clickInventoryBeltSlot(ServerPlayer player, int slot, int button, boolean shift) {
        if (!(player.containerMenu instanceof net.minecraft.world.inventory.InventoryMenu)
                || slot < 0 || slot >= NeoForgeBeltInventory.SIZE || (button != 0 && button != 1)) return;
        ItemStack beltStack = NeoForgeBeltMenu.findBeltStack(player);
        if (beltStack.isEmpty()) return;
        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(beltStack);
        if (slot >= belt.getContainerSize()) return;

        ItemStack existing = belt.getItem(slot).copy();
        if (shift && button == 0) {
            if (existing.isEmpty()) return;
            ItemStack remaining = existing.copy();
            player.getInventory().add(remaining);
            if (remaining.getCount() != existing.getCount()) {
                belt.setItem(slot, remaining.isEmpty() ? ItemStack.EMPTY : remaining);
                player.getInventory().setChanged();
                player.containerMenu.broadcastChanges();
            }
            return;
        }

        ItemStack carried = player.containerMenu.getCarried().copy();
        if (isBorrowedStack(carried) || (!carried.isEmpty()
                && carried.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)) return;

        if (button == 0) {
            if (carried.isEmpty()) {
                if (existing.isEmpty()) return;
                player.containerMenu.setCarried(existing);
                belt.setItem(slot, ItemStack.EMPTY);
            } else if (existing.isEmpty()) {
                if (!belt.canPlaceItem(slot, carried)) return;
                int moved = Math.min(carried.getCount(), Math.min(belt.getMaxStackSize(), carried.getMaxStackSize()));
                belt.setItem(slot, carried.copyWithCount(moved));
                carried.shrink(moved);
                player.containerMenu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
            } else if (ItemStack.isSameItemSameComponents(existing, carried)) {
                int room = Math.min(belt.getMaxStackSize(), existing.getMaxStackSize()) - existing.getCount();
                int moved = Math.min(Math.max(0, room), carried.getCount());
                if (moved <= 0) return;
                existing.grow(moved);
                carried.shrink(moved);
                belt.setItem(slot, existing);
                player.containerMenu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
            } else {
                if (!belt.canPlaceItem(slot, carried) || carried.getCount() > belt.getMaxStackSize()) return;
                belt.setItem(slot, carried);
                player.containerMenu.setCarried(existing);
            }
        } else {
            if (carried.isEmpty()) {
                if (existing.isEmpty()) return;
                int moved = (existing.getCount() + 1) / 2;
                player.containerMenu.setCarried(existing.copyWithCount(moved));
                existing.shrink(moved);
                belt.setItem(slot, existing.isEmpty() ? ItemStack.EMPTY : existing);
            } else if (existing.isEmpty()) {
                if (!belt.canPlaceItem(slot, carried)) return;
                belt.setItem(slot, carried.copyWithCount(1));
                carried.shrink(1);
                player.containerMenu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
            } else if (ItemStack.isSameItemSameComponents(existing, carried)) {
                int limit = Math.min(belt.getMaxStackSize(), existing.getMaxStackSize());
                if (existing.getCount() >= limit) return;
                existing.grow(1);
                carried.shrink(1);
                belt.setItem(slot, existing);
                player.containerMenu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
            } else {
                if (!belt.canPlaceItem(slot, carried) || carried.getCount() > belt.getMaxStackSize()) return;
                belt.setItem(slot, carried);
                player.containerMenu.setCarried(existing);
            }
        }
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }

    private static void depositCursorItem(ServerPlayer player) {
        ItemStack carried = player.containerMenu.getCarried();
        if (carried.isEmpty() || carried.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) return;
        ItemStack beltStack = NeoForgeBeltMenu.findBeltStack(player);
        if (beltStack.isEmpty()) return;

        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(beltStack);
        if (!belt.canAccept(carried)) return;

        for (int slot = 0; slot < belt.getContainerSize() && !carried.isEmpty(); slot++) {
            ItemStack existing = belt.getItem(slot);
            if (!existing.isEmpty()) {
                if (!ItemStack.isSameItemSameComponents(existing, carried)) continue;
                int limit = Math.min(belt.getMaxStackSize(), existing.getMaxStackSize());
                int moved = Math.min(carried.getCount(), limit - existing.getCount());
                if (moved <= 0) continue;
                existing.grow(moved);
                carried.shrink(moved);
                belt.setChanged();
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
        registrar.playToClient(NeoForgeRecoverCachedForPickResultPayload.TYPE, NeoForgeRecoverCachedForPickResultPayload.CODEC);
        registrar.playToServer(NeoForgeOpenBeltPayload.TYPE, NeoForgeOpenBeltPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) openBelt(player);
                });
        registrar.playToServer(NeoForgeInventoryBeltClickPayload.TYPE, NeoForgeInventoryBeltClickPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player)
                        clickInventoryBeltSlot(player, payload.slot(), payload.button(), payload.shift());
                });
        registrar.playToServer(NeoForgeDepositCursorItemPayload.TYPE, NeoForgeDepositCursorItemPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) depositCursorItem(player);
                });
        registrar.playToServer(NeoForgeDepositHeldPayload.TYPE, NeoForgeDepositHeldPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) NeoForgeBorrowedToolManager.depositHeld(player);
                });
        registrar.playToServer(NeoForgeDepositToBeltSlotPayload.TYPE, NeoForgeDepositToBeltSlotPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player)
                        NeoForgeBorrowedToolManager.depositToBeltSlot(player, payload.slot());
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
        registrar.playToServer(NeoForgeSwapBeltSlotPayload.TYPE, NeoForgeSwapBeltSlotPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player)
                        NeoForgeBorrowedToolManager.swapBeltSlot(player, payload.slot());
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
        registrar.playToServer(NeoForgeRecoverCachedItemPayload.TYPE, NeoForgeRecoverCachedItemPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) NeoForgeBorrowedToolManager.recoverCached(player);
                });
        registrar.playToServer(NeoForgeRecoverCachedForPickPayload.TYPE, NeoForgeRecoverCachedForPickPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        NeoForgeBorrowedToolManager.recoverCached(player);
                        PacketDistributor.sendToPlayer(player, new NeoForgeRecoverCachedForPickResultPayload());
                    }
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
