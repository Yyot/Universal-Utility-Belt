package com.universalutilitybelt;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record NeoForgeRecoverCachedForPickPayload() implements CustomPacketPayload {
    public static final Type<NeoForgeRecoverCachedForPickPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt", "recover_cached_for_pick"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NeoForgeRecoverCachedForPickPayload> CODEC =
            StreamCodec.unit(new NeoForgeRecoverCachedForPickPayload());
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}