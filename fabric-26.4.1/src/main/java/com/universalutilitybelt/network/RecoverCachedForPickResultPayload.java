package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record RecoverCachedForPickResultPayload() implements CustomPacketPayload {
    public static final Type<RecoverCachedForPickResultPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "recover_cached_for_pick_result"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RecoverCachedForPickResultPayload> CODEC =
            StreamCodec.unit(new RecoverCachedForPickResultPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}