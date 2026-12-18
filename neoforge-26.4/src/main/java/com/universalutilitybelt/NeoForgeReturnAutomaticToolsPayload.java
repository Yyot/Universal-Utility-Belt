package com.universalutilitybelt;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Requests return of currently borrowed tools selected by automatic mining. */
public record NeoForgeReturnAutomaticToolsPayload() implements CustomPacketPayload {
    public static final Type<NeoForgeReturnAutomaticToolsPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt", "return_automatic_tools"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NeoForgeReturnAutomaticToolsPayload> CODEC =
            StreamCodec.unit(new NeoForgeReturnAutomaticToolsPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
