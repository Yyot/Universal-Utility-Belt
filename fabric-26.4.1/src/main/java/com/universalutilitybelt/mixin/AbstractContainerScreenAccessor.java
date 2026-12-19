package com.universalutilitybelt.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exposes the screen's panel origin so slot positions can be computed in screen space. */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("leftPos")
    int universalutilitybelt$leftPos();

    @Accessor("menu")
    AbstractContainerMenu universalutilitybelt$getMenu();

    @Accessor("hoveredSlot")
    Slot universalutilitybelt$getHoveredSlot();

    @Accessor("mouseX")
    double universalutilitybelt$getMouseX();

    @Accessor("mouseY")
    double universalutilitybelt$getMouseY();

    @Accessor("leftPos")
    void universalutilitybelt$setLeftPos(int leftPos);

    @Accessor("topPos")
    int universalutilitybelt$topPos();

    @Invoker("updateSlotWidgets")
    void universalutilitybelt$refreshSlotWidgets();
}
