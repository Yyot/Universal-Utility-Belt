package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server acknowledgment for a cursor-held belt deposit request. */
public record StoreFromSlotResultPayload(int containerId, int slotIndex, int movedCount) implements CustomPacketPayload {
    public static final Type<StoreFromSlotResultPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "store_from_slot_result"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StoreFromSlotResultPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, StoreFromSlotResultPayload::containerId,
                    ByteBufCodecs.VAR_INT, StoreFromSlotResultPayload::slotIndex,
                    ByteBufCodecs.VAR_INT, StoreFromSlotResultPayload::movedCount,
                    StoreFromSlotResultPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
