package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SwapInventoryToolPayload(int slot) implements CustomPacketPayload {
    public static final Type<SwapInventoryToolPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "swap_inventory_tool"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SwapInventoryToolPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, SwapInventoryToolPayload::slot, SwapInventoryToolPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
