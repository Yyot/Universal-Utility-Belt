package com.universalutilitybelt;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-authoritative cursor deposit onto the exact belt slot clicked in an inventory screen. */
public record NeoForgeDepositOntoBeltPayload(int containerId, int menuSlot, boolean all)
        implements CustomPacketPayload {
    public static final Type<NeoForgeDepositOntoBeltPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("universalutilitybelt", "deposit_onto_belt"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NeoForgeDepositOntoBeltPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, NeoForgeDepositOntoBeltPayload::containerId,
                    ByteBufCodecs.VAR_INT, NeoForgeDepositOntoBeltPayload::menuSlot,
                    ByteBufCodecs.BOOL, NeoForgeDepositOntoBeltPayload::all,
                    NeoForgeDepositOntoBeltPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
