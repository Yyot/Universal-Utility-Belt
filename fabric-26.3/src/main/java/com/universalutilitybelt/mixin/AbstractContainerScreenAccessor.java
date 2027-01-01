package com.universalutilitybelt.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("leftPos") int universalutilitybelt$leftPos();
    @Accessor("topPos") int universalutilitybelt$topPos();
    @Accessor("menu") AbstractContainerMenu universalutilitybelt$getMenu();
    @Invoker("updateSlotWidgets") void universalutilitybelt$refreshSlotWidgets();
    @Accessor("hoveredSlot") net.minecraft.world.inventory.Slot universalutilitybelt$getHoveredSlot();
}
