package com.universalutilitybelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record NeoForgeClientOptionsPayload(boolean beltToolUse, boolean spyglass, boolean dirtRightClickShovel) implements CustomPacketPayload {
 public static final Type<NeoForgeClientOptionsPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt","client_options"));
 public static final StreamCodec<RegistryFriendlyByteBuf,NeoForgeClientOptionsPayload> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL,NeoForgeClientOptionsPayload::beltToolUse,ByteBufCodecs.BOOL,NeoForgeClientOptionsPayload::spyglass,ByteBufCodecs.BOOL,NeoForgeClientOptionsPayload::dirtRightClickShovel,NeoForgeClientOptionsPayload::new);
 @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}