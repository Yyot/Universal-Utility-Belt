package com.universalutilitybelt;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record NeoForgeSelectHotbarSlotPayload(int slot) implements CustomPacketPayload {
    public static final Type<NeoForgeSelectHotbarSlotPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt", "select_hotbar_slot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NeoForgeSelectHotbarSlotPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, NeoForgeSelectHotbarSlotPayload::slot, NeoForgeSelectHotbarSlotPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
