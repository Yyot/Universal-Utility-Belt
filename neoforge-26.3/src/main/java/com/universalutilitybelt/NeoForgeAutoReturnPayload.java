package com.universalutilitybelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record NeoForgeAutoReturnPayload(int slot, boolean enabled) implements CustomPacketPayload {
 public static final Type<NeoForgeAutoReturnPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt","auto_return"));
 public static final StreamCodec<RegistryFriendlyByteBuf,NeoForgeAutoReturnPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT,NeoForgeAutoReturnPayload::slot,ByteBufCodecs.BOOL,NeoForgeAutoReturnPayload::enabled,NeoForgeAutoReturnPayload::new);
 @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}