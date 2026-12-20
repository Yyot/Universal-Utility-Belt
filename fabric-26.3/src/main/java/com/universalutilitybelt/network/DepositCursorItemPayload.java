package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Requests depositing the server-authoritative cursor stack into the belt. */
public record DepositCursorItemPayload() implements CustomPacketPayload {
    public static final Type<DepositCursorItemPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "deposit_cursor_item"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DepositCursorItemPayload> CODEC =
            StreamCodec.unit(new DepositCursorItemPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
