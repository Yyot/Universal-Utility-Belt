package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeDepositHeldPayload;
import com.universalutilitybelt.NeoForgeDepositCursorItemPayload;
import com.universalutilitybelt.NeoForgeOpenBeltPayload;
import com.universalutilitybelt.NeoForgeReturnBorrowedPayload;
import com.universalutilitybelt.NeoForgeToggleBeltSlotPayload;
import com.universalutilitybelt.NeoForgeTogglePowerPayload;
import com.universalutilitybelt.NeoForgeClientOptionsPayload;
import com.universalutilitybelt.NeoForgeAutoReturnPayload;
import com.universalutilitybelt.NeoForgePermanentSlotPayload;
import com.universalutilitybelt.NeoForgeDepositToBeltSlotPayload;
import com.universalutilitybelt.NeoForgeInventoryBeltClickPayload;
import com.universalutilitybelt.NeoForgeSelectBeltSlotPayload;
import com.universalutilitybelt.NeoForgeSwapInventoryToolPayload;
import com.universalutilitybelt.NeoForgeSwapHotbarToolPayload;
import com.universalutilitybelt.NeoForgeSwapBeltSlotPayload;
import com.universalutilitybelt.NeoForgeRecoverCachedItemPayload;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Client-only outbound packet sender; kept separate from common server handlers. */
public final class NeoForgeClientNetwork {
    private NeoForgeClientNetwork() {}
    public static void openBelt() { ClientPacketDistributor.sendToServer(new NeoForgeOpenBeltPayload()); }
    public static void depositHeld() { ClientPacketDistributor.sendToServer(new NeoForgeDepositHeldPayload()); }
    public static void depositCursorItem() { ClientPacketDistributor.sendToServer(new NeoForgeDepositCursorItemPayload()); }
    public static void depositToBeltSlot(int slot) { ClientPacketDistributor.sendToServer(new NeoForgeDepositToBeltSlotPayload(slot)); }
    public static void clickInventoryBeltSlot(int slot, int button, boolean shift) { ClientPacketDistributor.sendToServer(new NeoForgeInventoryBeltClickPayload(slot, button, shift)); }
    public static void selectBeltSlot(int slot) { ClientPacketDistributor.sendToServer(new NeoForgeSelectBeltSlotPayload(slot)); }
    public static void swapInventoryTool(int slot) { ClientPacketDistributor.sendToServer(new NeoForgeSwapInventoryToolPayload(slot)); }
    public static void swapHotbarTool(int slot) { ClientPacketDistributor.sendToServer(new NeoForgeSwapHotbarToolPayload(slot)); }
    public static void swapBeltSlot(int slot) { ClientPacketDistributor.sendToServer(new NeoForgeSwapBeltSlotPayload(slot)); }
    public static void recoverCached() { ClientPacketDistributor.sendToServer(new NeoForgeRecoverCachedItemPayload()); }
    public static void recoverCachedBeforePickBlock() { ClientPacketDistributor.sendToServer(new com.universalutilitybelt.NeoForgeRecoverCachedForPickPayload()); }
    public static void toggleBeltSlot(int slot, boolean wholeStack) { toggleBeltSlot(slot, wholeStack, false); }
    public static void toggleBeltSlot(int slot, boolean wholeStack, boolean automatic) {
        ClientPacketDistributor.sendToServer(new NeoForgeToggleBeltSlotPayload(slot, wholeStack, automatic));
    }
    public static void returnAutomaticTools() { ClientPacketDistributor.sendToServer(new com.universalutilitybelt.NeoForgeReturnAutomaticToolsPayload()); }
    public static void returnBorrowed() { ClientPacketDistributor.sendToServer(new NeoForgeReturnBorrowedPayload(false)); }
    public static void forceReturnBorrowed() { ClientPacketDistributor.sendToServer(new NeoForgeReturnBorrowedPayload(true)); }
    public static void setPowerEnabled(boolean enabled) { ClientPacketDistributor.sendToServer(new NeoForgeTogglePowerPayload(enabled)); }
    public static void setUseOptions(boolean toolUse, boolean spyglass, boolean dirtShovel) { ClientPacketDistributor.sendToServer(new NeoForgeClientOptionsPayload(toolUse, spyglass, dirtShovel)); }
    public static void setAutoReturn(int slot, boolean enabled) { ClientPacketDistributor.sendToServer(new NeoForgeAutoReturnPayload(slot, enabled)); }
    public static void setPermanentToolSlot(boolean enabled, int slot) { ClientPacketDistributor.sendToServer(new NeoForgePermanentSlotPayload(enabled, slot)); }
}
