package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record OpenBeltPayload() implements CustomPacketPayload {
    public static final Type<OpenBeltPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "open_belt"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenBeltPayload> CODEC = StreamCodec.unit(new OpenBeltPayload());
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
