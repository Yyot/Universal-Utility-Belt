package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SelectBeltSlotPayload(int slot) implements CustomPacketPayload {
    public static final Type<SelectBeltSlotPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "select_belt_slot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SelectBeltSlotPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SelectBeltSlotPayload::slot, SelectBeltSlotPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
