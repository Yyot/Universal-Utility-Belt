package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SetAutoReturnPayload(int slot, boolean enabled) implements CustomPacketPayload {
    public static final Type<SetAutoReturnPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "set_auto_return"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetAutoReturnPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, SetAutoReturnPayload::slot,
                    ByteBufCodecs.BOOL, SetAutoReturnPayload::enabled, SetAutoReturnPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}