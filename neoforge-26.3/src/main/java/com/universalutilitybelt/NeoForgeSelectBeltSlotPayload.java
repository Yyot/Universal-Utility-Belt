package com.universalutilitybelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record NeoForgeSelectBeltSlotPayload(int slot) implements CustomPacketPayload {
 public static final Type<NeoForgeSelectBeltSlotPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt","select_belt_slot"));
 public static final StreamCodec<RegistryFriendlyByteBuf,NeoForgeSelectBeltSlotPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT,NeoForgeSelectBeltSlotPayload::slot,NeoForgeSelectBeltSlotPayload::new);
 @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}