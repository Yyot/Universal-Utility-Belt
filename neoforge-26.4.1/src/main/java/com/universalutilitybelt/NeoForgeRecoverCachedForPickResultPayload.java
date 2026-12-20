package com.universalutilitybelt;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record NeoForgeRecoverCachedForPickResultPayload() implements CustomPacketPayload {
    public static final Type<NeoForgeRecoverCachedForPickResultPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt", "recover_cached_for_pick_result"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NeoForgeRecoverCachedForPickResultPayload> CODEC =
            StreamCodec.unit(new NeoForgeRecoverCachedForPickResultPayload());
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}