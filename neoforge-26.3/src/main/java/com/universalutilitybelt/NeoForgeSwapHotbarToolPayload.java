package com.universalutilitybelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record NeoForgeSwapHotbarToolPayload(int slot) implements CustomPacketPayload {
 public static final Type<NeoForgeSwapHotbarToolPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt","swap_hotbar_tool"));
 public static final StreamCodec<RegistryFriendlyByteBuf,NeoForgeSwapHotbarToolPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT,NeoForgeSwapHotbarToolPayload::slot,NeoForgeSwapHotbarToolPayload::new);
 @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}