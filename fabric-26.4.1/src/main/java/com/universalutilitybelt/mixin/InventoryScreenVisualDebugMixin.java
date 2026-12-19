package com.universalutilitybelt.mixin;

import com.universalutilitybelt.client.ScreenVisualDebugTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public abstract class InventoryScreenVisualDebugMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void universalutilitybelt$drawScreenTrace(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        ScreenVisualDebugTracker.render((AbstractContainerScreen<?>) (Object) this, graphics);
    }
}
