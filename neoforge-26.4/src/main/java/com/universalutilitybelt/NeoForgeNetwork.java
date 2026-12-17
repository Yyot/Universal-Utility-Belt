package com.universalutilitybelt;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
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
    }

    private static final class ItemStackLookup {
        static void open(ServerPlayer player) {
            var attachment = eu.pb4.trinkets.api.TrinketsApi.getAttachment(player);
            net.minecraft.world.item.ItemStack belt = net.minecraft.world.item.ItemStack.EMPTY;
            if (attachment != null) {
                var slot = attachment.getInventory("legs/belt");
                if (slot != null && slot.getContainerSize() > 0
                        && slot.getItem(0).getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)
                    belt = slot.getItem(0);
            }
            if (belt.isEmpty()) {
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    var stack = player.getInventory().getItem(i);
                    if (stack.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) {
                        belt = stack;
                        break;
                    }
                }
            }
            if (belt.isEmpty()) return;
            final var selected = belt;
            player.openMenu(new SimpleMenuProvider(
                    (id, inventory, p) -> new NeoForgeBeltMenu(id, inventory, selected),
                    Component.translatable("container.universalutilitybelt.belt")));
        }
    }

    public static void openBelt() {
        PacketDistributor.sendToServer(new NeoForgeOpenBeltPayload());
    }
}
