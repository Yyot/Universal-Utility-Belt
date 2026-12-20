package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Right-click an empty slot while the cursor holds a belt: take the belt's next tool out into that slot.
 * {@code slotIndex} is the position in the open menu's slot list, not a container index.
 */
public record WithdrawFromBeltPayload(int containerId, int slotIndex) implements CustomPacketPayload {
    public static final Type<WithdrawFromBeltPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "withdraw_from_belt"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WithdrawFromBeltPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, WithdrawFromBeltPayload::containerId,
                    ByteBufCodecs.VAR_INT, WithdrawFromBeltPayload::slotIndex, WithdrawFromBeltPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
