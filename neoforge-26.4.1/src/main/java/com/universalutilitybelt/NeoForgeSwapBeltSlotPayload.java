package com.universalutilitybelt;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record NeoForgeSwapBeltSlotPayload(int slot) implements CustomPacketPayload {
    public static final Type<NeoForgeSwapBeltSlotPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt", "swap_belt_slot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NeoForgeSwapBeltSlotPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, NeoForgeSwapBeltSlotPayload::slot,
                    NeoForgeSwapBeltSlotPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
