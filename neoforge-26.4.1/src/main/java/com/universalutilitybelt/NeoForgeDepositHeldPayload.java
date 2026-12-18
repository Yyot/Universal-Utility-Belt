package com.universalutilitybelt;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record NeoForgeDepositHeldPayload() implements CustomPacketPayload {
    public static final Type<NeoForgeDepositHeldPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt", "deposit_held"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NeoForgeDepositHeldPayload> CODEC =
            StreamCodec.unit(new NeoForgeDepositHeldPayload());
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
