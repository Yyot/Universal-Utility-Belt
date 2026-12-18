package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Belt on the cursor, left-click an item in a slot: store that item in the belt.
 * {@code slotIndex} is the position in the open menu's slot list, not a container index.
 */
public record StoreFromSlotPayload(int containerId, int slotIndex) implements CustomPacketPayload {
    public static final Type<StoreFromSlotPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "store_from_slot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StoreFromSlotPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, StoreFromSlotPayload::containerId,
                    ByteBufCodecs.VAR_INT, StoreFromSlotPayload::slotIndex, StoreFromSlotPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
