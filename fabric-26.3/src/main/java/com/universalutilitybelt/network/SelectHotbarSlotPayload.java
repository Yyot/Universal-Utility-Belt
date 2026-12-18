package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SelectHotbarSlotPayload(int slot) implements CustomPacketPayload {
    public static final Type<SelectHotbarSlotPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "select_hotbar_slot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SelectHotbarSlotPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, SelectHotbarSlotPayload::slot, SelectHotbarSlotPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}