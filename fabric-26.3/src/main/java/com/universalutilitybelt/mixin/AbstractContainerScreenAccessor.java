package com.universalutilitybelt.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("leftPos") int universalutilitybelt$leftPos();
    @Accessor("topPos") int universalutilitybelt$topPos();
    @Invoker("updateSlotWidgets") void universalutilitybelt$refreshSlotWidgets();
}
