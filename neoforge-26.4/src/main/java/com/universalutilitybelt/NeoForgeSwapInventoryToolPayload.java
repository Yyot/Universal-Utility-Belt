package com.universalutilitybelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record NeoForgeSwapInventoryToolPayload(int slot) implements CustomPacketPayload {
 public static final Type<NeoForgeSwapInventoryToolPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt","swap_inventory_tool"));
 public static final StreamCodec<RegistryFriendlyByteBuf,NeoForgeSwapInventoryToolPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT,NeoForgeSwapInventoryToolPayload::slot,NeoForgeSwapInventoryToolPayload::new);
 @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}