package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record RecoverCachedForPickPayload() implements CustomPacketPayload {
    public static final Type<RecoverCachedForPickPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "recover_cached_for_pick"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RecoverCachedForPickPayload> CODEC =
            StreamCodec.unit(new RecoverCachedForPickPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}