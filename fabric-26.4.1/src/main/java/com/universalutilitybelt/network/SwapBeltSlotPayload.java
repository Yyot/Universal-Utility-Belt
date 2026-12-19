package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Radial left-click: permanently withdraw the belt item, swapping it with the selected hotbar stack. */
public record SwapBeltSlotPayload(int slot) implements CustomPacketPayload {
    public static final Type<SwapBeltSlotPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "swap_belt_slot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SwapBeltSlotPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, SwapBeltSlotPayload::slot, SwapBeltSlotPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
