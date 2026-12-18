package com.universalutilitybelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record NeoForgeRecoverCachedItemPayload() implements CustomPacketPayload {
 public static final Type<NeoForgeRecoverCachedItemPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt","recover_cached_item"));
 public static final StreamCodec<RegistryFriendlyByteBuf,NeoForgeRecoverCachedItemPayload> CODEC = StreamCodec.unit(new NeoForgeRecoverCachedItemPayload());
 @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}