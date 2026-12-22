package com.universalutilitybelt.mixin;

import com.universalutilitybelt.client.ScreenVisualDebugTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenVisualDebugMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), remap = false)
    private void universalutilitybelt$beginScreenTrace(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        ScreenVisualDebugTracker.beginFrame((InventoryScreen) (Object) this);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"), remap = false)
    private void universalutilitybelt$drawScreenTrace(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        ScreenVisualDebugTracker.render((InventoryScreen) (Object) this, graphics, mouseX, mouseY);
    }
}
