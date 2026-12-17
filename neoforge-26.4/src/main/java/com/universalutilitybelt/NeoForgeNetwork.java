package com.universalutilitybelt;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.minecraft.world.SimpleMenuProvider;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class NeoForgeNetwork {
    private NeoForgeNetwork() {}
    private record Borrowed(int beltSlot, int hotbarSlot, net.minecraft.world.item.ItemStack previousStack) {}
    private static final Map<UUID, Borrowed> ACTIVE = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> POWER = new ConcurrentHashMap<>();
    public static boolean isPowerEnabled(ServerPlayer player) { return POWER.getOrDefault(player.getUUID(), true); }
    public static void returnBorrowedOnExit(ServerPlayer player) {
        ItemStackLookup.returnBorrowed(player);
        POWER.remove(player.getUUID());
    }
    public static void returnAllOnShutdown(net.minecraft.server.MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) returnBorrowedOnExit(player);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(NeoForgeOpenBeltPayload.TYPE, NeoForgeOpenBeltPayload.CODEC,
                (payload, context) -> {
                    if (!(context.player() instanceof ServerPlayer player)) return;
                    ItemStackLookup.open(player);
                });
        registrar.playToServer(NeoForgeDepositHeldPayload.TYPE, NeoForgeDepositHeldPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) ItemStackLookup.depositHeld(player);
                });
        registrar.playToServer(NeoForgeToggleBeltSlotPayload.TYPE, NeoForgeToggleBeltSlotPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) ItemStackLookup.toggle(player, payload.slot(), payload.takeWholeStack());
                });
        registrar.playToServer(NeoForgeReturnBorrowedPayload.TYPE, NeoForgeReturnBorrowedPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) ItemStackLookup.returnBorrowed(player);
                });
        registrar.playToServer(NeoForgeTogglePowerPayload.TYPE, NeoForgeTogglePowerPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) POWER.put(player.getUUID(), payload.enabled());
                });
    }

    private static final class ItemStackLookup {
        static void toggle(ServerPlayer player, int beltSlot, boolean wholeStack) {
            Borrowed previous = ACTIVE.get(player.getUUID());
            if (previous != null) {
                returnBorrowed(player);
                if (previous.beltSlot() == beltSlot) return;
            }
            if (beltSlot < 0 || beltSlot >= NeoForgeBeltInventory.SIZE) return;
            var beltStack = find(player);
            if (beltStack.isEmpty()) return;
            int hotbar = player.getInventory().getSelectedSlot();
            var hand = player.getInventory().getItem(hotbar);
            net.minecraft.world.item.ItemStack previousStack = hand.copy();
            NeoForgeBeltInventory inventory = new NeoForgeBeltInventory(beltStack);
            var chosen = inventory.getItem(beltSlot);
            if (chosen.isEmpty()) return;
            var borrowed = wholeStack ? chosen.copy() : chosen.copyWithCount(1);
            if (wholeStack || chosen.getCount() == 1) inventory.setItem(beltSlot, net.minecraft.world.item.ItemStack.EMPTY);
            else { chosen.shrink(1); inventory.setItem(beltSlot, chosen); }
            player.getInventory().setItem(hotbar, borrowed);
            ACTIVE.put(player.getUUID(), new Borrowed(beltSlot, hotbar, previousStack));
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        }

        static void returnBorrowed(ServerPlayer player) {
            Borrowed borrowed = ACTIVE.remove(player.getUUID());
            if (borrowed == null) return;
            var beltStack = find(player);
            var inventory = player.getInventory();
            var held = inventory.getItem(borrowed.hotbarSlot());

            if (!held.isEmpty()) {
                boolean returnedToBelt = false;
                if (!beltStack.isEmpty()) {
                    NeoForgeBeltInventory belt = new NeoForgeBeltInventory(beltStack);
                    if (belt.getItem(borrowed.beltSlot()).isEmpty()) {
                        belt.setItem(borrowed.beltSlot(), held.copy());
                        returnedToBelt = true;
                    }
                }
                if (!returnedToBelt && !inventory.add(held.copy())) {
                    ACTIVE.put(player.getUUID(), borrowed);
                    return;
                }
            }

            inventory.setItem(borrowed.hotbarSlot(), borrowed.previousStack().copy());
            inventory.setChanged();
            player.containerMenu.broadcastChanges();
        }

        static void depositHeld(ServerPlayer player) {
            var beltStack = find(player);
            if (beltStack.isEmpty()) return;
            int selected = player.getInventory().getSelectedSlot();
            var held = player.getInventory().getItem(selected);
            if (held.isEmpty() || held.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) return;
            NeoForgeBeltInventory inventory = new NeoForgeBeltInventory(beltStack);
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                if (inventory.getItem(i).isEmpty() && inventory.canPlaceItem(i, held)) {
                    inventory.setItem(i, held.copy());
                    player.getInventory().setItem(selected, net.minecraft.world.item.ItemStack.EMPTY);
                    player.getInventory().setChanged();
                    player.containerMenu.broadcastChanges();
                    player.sendSystemMessage(Component.literal("Deposited into Utility Belt."), true);
                    return;
                }
            }
            player.sendSystemMessage(Component.literal("No available belt slot for that item."), true);
        }

        private static net.minecraft.world.item.ItemStack find(ServerPlayer player) {
            var attachment = eu.pb4.trinkets.api.TrinketsApi.getAttachment(player);
            if (attachment != null) {
                var slot = attachment.getInventory("legs/belt");
                if (slot != null && slot.getContainerSize() > 0
                        && slot.getItem(0).getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)
                    return slot.getItem(0);
            }
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                var stack = player.getInventory().getItem(i);
                if (stack.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) return stack;
            }
            return net.minecraft.world.item.ItemStack.EMPTY;
        }

        static void open(ServerPlayer player) {
            net.minecraft.world.item.ItemStack belt = find(player);
            if (belt.isEmpty()) return;
            final var selected = belt;
            player.openMenu(new SimpleMenuProvider(
                    (id, inventory, p) -> new NeoForgeBeltMenu(id, inventory, selected),
                    Component.translatable("container.universalutilitybelt.belt")));
        }
    }

}
