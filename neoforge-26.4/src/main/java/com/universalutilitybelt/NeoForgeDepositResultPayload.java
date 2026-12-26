package com.universalutilitybelt;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record NeoForgeDepositResultPayload(int containerId, int slot, boolean success) implements CustomPacketPayload {
    public static final Type<NeoForgeDepositResultPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt", "deposit_result"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NeoForgeDepositResultPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, NeoForgeDepositResultPayload::containerId,
                    ByteBufCodecs.VAR_INT, NeoForgeDepositResultPayload::slot,
                    ByteBufCodecs.BOOL, NeoForgeDepositResultPayload::success,
                    NeoForgeDepositResultPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
