package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record DepositHeldItemPayload() implements CustomPacketPayload {
    public static final Type<DepositHeldItemPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "deposit_held_item"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DepositHeldItemPayload> CODEC =
            StreamCodec.unit(new DepositHeldItemPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
