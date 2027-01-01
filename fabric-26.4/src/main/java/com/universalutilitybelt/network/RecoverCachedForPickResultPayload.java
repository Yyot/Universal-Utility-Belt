package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record RecoverCachedForPickResultPayload(boolean recovered) implements CustomPacketPayload {
    public static final Type<RecoverCachedForPickResultPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "recover_cached_for_pick_result"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RecoverCachedForPickResultPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, RecoverCachedForPickResultPayload::recovered,
                    RecoverCachedForPickResultPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
