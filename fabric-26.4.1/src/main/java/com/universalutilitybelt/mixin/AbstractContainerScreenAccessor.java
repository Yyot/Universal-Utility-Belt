package com.universalutilitybelt.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exposes stable screen geometry and resolves the hovered menu slot from the live mouse position. */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenAccessor {
    @Accessor("leftPos") public abstract int universalutilitybelt$leftPos();
    @Accessor("menu") public abstract AbstractContainerMenu universalutilitybelt$getMenu();
    @Accessor("leftPos") public abstract void universalutilitybelt$setLeftPos(int leftPos);
    @Accessor("topPos") public abstract int universalutilitybelt$topPos();
    @Invoker("updateSlotWidgets") public abstract void universalutilitybelt$refreshSlotWidgets();

    public Slot universalutilitybelt$getHoveredSlot() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.getWindow() == null) return null;
        double mouseX = client.mouseHandler.getScaledXPos(client.getWindow());
        double mouseY = client.mouseHandler.getScaledYPos(client.getWindow());
        int left = universalutilitybelt$leftPos();
        int top = universalutilitybelt$topPos();
        for (Slot slot : universalutilitybelt$getMenu().slots) {
            if (slot.isActive() && mouseX >= left + slot.x && mouseX < left + slot.x + 16
                    && mouseY >= top + slot.y && mouseY < top + slot.y + 16) return slot;
        }
        return null;
    }
}
