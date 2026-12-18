package com.universalutilitybelt;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record NeoForgeOpenBeltPayload() implements CustomPacketPayload {
    public static final Type<NeoForgeOpenBeltPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt", "open_belt"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NeoForgeOpenBeltPayload> CODEC =
            StreamCodec.unit(new NeoForgeOpenBeltPayload());
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
