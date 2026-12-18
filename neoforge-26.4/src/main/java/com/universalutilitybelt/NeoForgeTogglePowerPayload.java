package com.universalutilitybelt;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record NeoForgeTogglePowerPayload(boolean enabled) implements CustomPacketPayload {
    public static final Type<NeoForgeTogglePowerPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt", "toggle_power"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NeoForgeTogglePowerPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, NeoForgeTogglePowerPayload::enabled, NeoForgeTogglePowerPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
