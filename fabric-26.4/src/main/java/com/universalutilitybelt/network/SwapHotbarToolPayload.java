package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SwapHotbarToolPayload(int slot) implements CustomPacketPayload {
    public static final Type<SwapHotbarToolPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "swap_hotbar_tool"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SwapHotbarToolPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, SwapHotbarToolPayload::slot, SwapHotbarToolPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
