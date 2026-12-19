package com.universalutilitybelt.network;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Clicking a tool-holding cursor onto a belt item in any container screen.
 * {@code slotIndex} is the position in the open menu's slot list, not a container index.
 */
public record DepositOntoBeltPayload(int containerId, int slotIndex, boolean takeWholeStack) implements CustomPacketPayload {
    public static final Type<DepositOntoBeltPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "deposit_onto_belt"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DepositOntoBeltPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, DepositOntoBeltPayload::containerId,
                    ByteBufCodecs.VAR_INT, DepositOntoBeltPayload::slotIndex,
                    ByteBufCodecs.BOOL, DepositOntoBeltPayload::takeWholeStack, DepositOntoBeltPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
