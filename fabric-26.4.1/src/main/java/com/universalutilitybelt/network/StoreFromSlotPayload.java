package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Belt on the cursor: left-click stores one item from the clicked stack;
 * right-click stores as much of the clicked stack as fits. {@code slotIndex} is the position in the open
 * menu's slot list, not a container index.
 */
public record StoreFromSlotPayload(int containerId, int slotIndex, boolean takeWholeStack) implements CustomPacketPayload {
    public static final Type<StoreFromSlotPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "store_from_slot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StoreFromSlotPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, StoreFromSlotPayload::containerId,
                    ByteBufCodecs.VAR_INT, StoreFromSlotPayload::slotIndex,
                    net.minecraft.network.codec.ByteBufCodecs.BOOL, StoreFromSlotPayload::takeWholeStack,
                    StoreFromSlotPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
