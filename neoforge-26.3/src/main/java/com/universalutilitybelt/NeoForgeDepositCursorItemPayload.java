package com.universalutilitybelt;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Requests depositing the server-authoritative cursor stack into the belt. */
public record NeoForgeDepositCursorItemPayload() implements CustomPacketPayload {
    public static final Type<NeoForgeDepositCursorItemPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt", "deposit_cursor_item"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NeoForgeDepositCursorItemPayload> CODEC =
            StreamCodec.unit(new NeoForgeDepositCursorItemPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
