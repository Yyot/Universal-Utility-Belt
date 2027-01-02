package com.universalutilitybelt.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exposes screen geometry and menu access for inventory layout mixins. */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("leftPos") int universalutilitybelt$leftPos();
    @Accessor("menu") AbstractContainerMenu universalutilitybelt$getMenu();
    @Accessor("leftPos") void universalutilitybelt$setLeftPos(int leftPos);
    @Accessor("topPos") int universalutilitybelt$topPos();
    @Invoker("updateSlotWidgets") void universalutilitybelt$refreshSlotWidgets();

}
