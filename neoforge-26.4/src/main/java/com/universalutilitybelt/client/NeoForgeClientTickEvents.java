package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeNetwork;
import com.universalutilitybelt.NeoForgeBeltMenu;
import com.universalutilitybelt.NeoForgeBeltInventory;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class NeoForgeClientTickEvents {\n    private static int lastSelectedSlot = -1;
    private NeoForgeClientTickEvents() {}

    public static void clientTick(ClientTickEvent.Post event) {
        if (Minecraft.getInstance().player == null) { lastSelectedSlot = -1; return; }\n        int selected = Minecraft.getInstance().player.getInventory().getSelectedSlot();\n        if (lastSelectedSlot != -1 && selected != lastSelectedSlot) NeoForgeNetwork.returnBorrowed();\n        lastSelectedSlot = selected;
        if (NeoForgeClientEvents.openBeltKeyDown()) NeoForgeNetwork.openBelt();
        if (NeoForgeClientEvents.depositHeldKeyDown()) NeoForgeNetwork.depositHeld();\n        if (NeoForgeClientEvents.radialMenuKeyDown()) {\n            ItemStack beltStack = NeoForgeBeltMenu.findBeltStack(Minecraft.getInstance().player);\n            if (!beltStack.isEmpty()) Minecraft.getInstance().setScreen(new NeoForgeRadialScreen(new NeoForgeBeltInventory(beltStack)));\n        }
    }
}
