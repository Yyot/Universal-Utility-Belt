package com.universalutilitybelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record NeoForgeDepositToBeltSlotPayload(int slot) implements CustomPacketPayload {
 public static final Type<NeoForgeDepositToBeltSlotPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt","deposit_to_belt_slot"));
 public static final StreamCodec<RegistryFriendlyByteBuf,NeoForgeDepositToBeltSlotPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT,NeoForgeDepositToBeltSlotPayload::slot,NeoForgeDepositToBeltSlotPayload::new);
 @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}