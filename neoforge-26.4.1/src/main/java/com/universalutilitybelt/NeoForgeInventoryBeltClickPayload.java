package com.universalutilitybelt;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-authoritative mouse interaction with a pouch shown beside the player inventory. */
public record NeoForgeInventoryBeltClickPayload(int slot, int button, boolean shift) implements CustomPacketPayload {
    public static final Type<NeoForgeInventoryBeltClickPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBeltNeoForge.MOD_ID, "inventory_belt_click"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NeoForgeInventoryBeltClickPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, NeoForgeInventoryBeltClickPayload::slot,
                    ByteBufCodecs.VAR_INT, NeoForgeInventoryBeltClickPayload::button,
                    ByteBufCodecs.BOOL, NeoForgeInventoryBeltClickPayload::shift,
                    NeoForgeInventoryBeltClickPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}