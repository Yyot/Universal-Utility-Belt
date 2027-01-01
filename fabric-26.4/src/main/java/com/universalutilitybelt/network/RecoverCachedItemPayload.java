package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record RecoverCachedItemPayload() implements CustomPacketPayload {
    public static final Type<RecoverCachedItemPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "recover_cached_item"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RecoverCachedItemPayload> CODEC =
            StreamCodec.unit(new RecoverCachedItemPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}