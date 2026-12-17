package com.universalutilitybelt;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.minecraft.world.SimpleMenuProvider;

public final class NeoForgeNetwork {
    private NeoForgeNetwork() {}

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
    }

    private static final class ItemStackLookup {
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
                    player.displayClientMessage(Component.literal("Deposited into Utility Belt."), true);
                    return;
                }
            }
            player.displayClientMessage(Component.literal("No available belt slot for that item."), true);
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

    public static void openBelt() {
        ClientPacketDistributor.sendToServer(new NeoForgeOpenBeltPayload());
    }

    public static void depositHeld() {
        PacketDistributor.sendToServer(new NeoForgeDepositHeldPayload());
    }
}
