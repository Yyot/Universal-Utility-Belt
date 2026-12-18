package com.universalutilitybelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record NeoForgeReturnBorrowedPayload(boolean force) implements CustomPacketPayload {
 public static final Type<NeoForgeReturnBorrowedPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt","return_borrowed"));
 public static final StreamCodec<RegistryFriendlyByteBuf,NeoForgeReturnBorrowedPayload> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL,NeoForgeReturnBorrowedPayload::force,NeoForgeReturnBorrowedPayload::new);
 @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}