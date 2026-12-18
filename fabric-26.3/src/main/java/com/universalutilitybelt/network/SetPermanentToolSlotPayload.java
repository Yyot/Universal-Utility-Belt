package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SetPermanentToolSlotPayload(boolean enabled, int slot) implements CustomPacketPayload {
    public static final Type<SetPermanentToolSlotPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "set_permanent_tool_slot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetPermanentToolSlotPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, SetPermanentToolSlotPayload::enabled,
                    ByteBufCodecs.VAR_INT, SetPermanentToolSlotPayload::slot, SetPermanentToolSlotPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
