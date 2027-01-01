package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record ToggleActiveBeltSlotPayload(int slot, boolean takeWholeStack, boolean automaticToolSelection) implements CustomPacketPayload {
    public ToggleActiveBeltSlotPayload(int slot, boolean takeWholeStack) { this(slot, takeWholeStack, false); }
    public static final Type<ToggleActiveBeltSlotPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "toggle_active_belt_slot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ToggleActiveBeltSlotPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, ToggleActiveBeltSlotPayload::slot, ByteBufCodecs.BOOL, ToggleActiveBeltSlotPayload::takeWholeStack,
                    ByteBufCodecs.BOOL, ToggleActiveBeltSlotPayload::automaticToolSelection, ToggleActiveBeltSlotPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
