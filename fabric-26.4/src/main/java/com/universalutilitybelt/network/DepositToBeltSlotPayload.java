package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record DepositToBeltSlotPayload(int slot) implements CustomPacketPayload {
    public static final Type<DepositToBeltSlotPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "deposit_to_belt_slot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DepositToBeltSlotPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, DepositToBeltSlotPayload::slot, DepositToBeltSlotPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
