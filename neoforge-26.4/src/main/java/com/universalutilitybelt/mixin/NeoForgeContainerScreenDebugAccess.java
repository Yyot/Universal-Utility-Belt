package com.universalutilitybelt.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Public accessor used by the client-side inventory visual diagnostics. */
@Mixin(AbstractContainerScreen.class)
public interface NeoForgeContainerScreenDebugAccess {
    @Accessor("leftPos") int universalutilitybelt$debugLeft();
    @Accessor("topPos") int universalutilitybelt$debugTop();
    @Accessor("menu") AbstractContainerMenu universalutilitybelt$debugMenu();
}
