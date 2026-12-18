package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SetUseOptionsPayload(boolean beltEnabled, boolean beltToolUse, boolean spyglass, boolean dirtRightClickShovel) implements CustomPacketPayload {
    public static final Type<SetUseOptionsPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "set_use_options"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetUseOptionsPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, SetUseOptionsPayload::beltEnabled,
                    ByteBufCodecs.BOOL, SetUseOptionsPayload::beltToolUse,
                    ByteBufCodecs.BOOL, SetUseOptionsPayload::spyglass,
                    ByteBufCodecs.BOOL, SetUseOptionsPayload::dirtRightClickShovel, SetUseOptionsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
