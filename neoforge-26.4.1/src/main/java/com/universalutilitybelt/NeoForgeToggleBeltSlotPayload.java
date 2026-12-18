package com.universalutilitybelt;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record NeoForgeToggleBeltSlotPayload(int slot, boolean takeWholeStack, boolean automaticToolSelection) implements CustomPacketPayload {
    public static final Type<NeoForgeToggleBeltSlotPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt", "toggle_belt_slot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NeoForgeToggleBeltSlotPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, NeoForgeToggleBeltSlotPayload::slot,
                    ByteBufCodecs.BOOL, NeoForgeToggleBeltSlotPayload::takeWholeStack,
                    ByteBufCodecs.BOOL, NeoForgeToggleBeltSlotPayload::automaticToolSelection,
                    NeoForgeToggleBeltSlotPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
