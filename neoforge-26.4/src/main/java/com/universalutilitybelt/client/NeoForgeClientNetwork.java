package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeDepositHeldPayload;
import com.universalutilitybelt.NeoForgeOpenBeltPayload;
import com.universalutilitybelt.NeoForgeReturnBorrowedPayload;
import com.universalutilitybelt.NeoForgeToggleBeltSlotPayload;
import com.universalutilitybelt.NeoForgeTogglePowerPayload;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Client-only outbound packet sender; kept separate from common server handlers. */
public final class NeoForgeClientNetwork {
    private NeoForgeClientNetwork() {}
    public static void openBelt() { ClientPacketDistributor.sendToServer(new NeoForgeOpenBeltPayload()); }
    public static void depositHeld() { ClientPacketDistributor.sendToServer(new NeoForgeDepositHeldPayload()); }
    public static void toggleBeltSlot(int slot, boolean wholeStack) {
        ClientPacketDistributor.sendToServer(new NeoForgeToggleBeltSlotPayload(slot, wholeStack));
    }
    public static void returnBorrowed() { ClientPacketDistributor.sendToServer(new NeoForgeReturnBorrowedPayload()); }
    public static void setPowerEnabled(boolean enabled) { ClientPacketDistributor.sendToServer(new NeoForgeTogglePowerPayload(enabled)); }
}
