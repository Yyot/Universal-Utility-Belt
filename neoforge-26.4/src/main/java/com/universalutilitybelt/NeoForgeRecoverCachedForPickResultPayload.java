package com.universalutilitybelt;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record NeoForgeRecoverCachedForPickResultPayload(boolean recovered) implements CustomPacketPayload {
    public static final Type<NeoForgeRecoverCachedForPickResultPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt", "recover_cached_for_pick_result"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NeoForgeRecoverCachedForPickResultPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, NeoForgeRecoverCachedForPickResultPayload::recovered,
                    NeoForgeRecoverCachedForPickResultPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
