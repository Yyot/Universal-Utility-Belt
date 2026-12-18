package com.universalutilitybelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record NeoForgePermanentSlotPayload(boolean enabled, int slot) implements CustomPacketPayload {
 public static final Type<NeoForgePermanentSlotPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt","permanent_slot"));
 public static final StreamCodec<RegistryFriendlyByteBuf,NeoForgePermanentSlotPayload> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL,NeoForgePermanentSlotPayload::enabled,ByteBufCodecs.VAR_INT,NeoForgePermanentSlotPayload::slot,NeoForgePermanentSlotPayload::new);
 @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}