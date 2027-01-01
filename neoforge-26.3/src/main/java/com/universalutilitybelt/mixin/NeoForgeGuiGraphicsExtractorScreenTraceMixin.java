package com.universalutilitybelt.mixin;

import com.universalutilitybelt.client.NeoForgeScreenVisualDebugTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Records actual GUI draw submissions during inventory extraction. This catches
 * accessory pop-outs that Trinkets draws without adding slots to the menu list.
 */
@Mixin(GuiGraphicsExtractor.class)
public abstract class NeoForgeGuiGraphicsExtractorScreenTraceMixin {
    @Inject(method = "fill(IIIII)V", at = @At("HEAD"), remap = false)
    private void universalutilitybelt$traceFill(int x0, int y0, int x1, int y1, int color, CallbackInfo ci) {
        NeoForgeScreenVisualDebugTracker.recordDraw((GuiGraphicsExtractor) (Object) this,
                "fill", x0, y0, x1 - x0, y1 - y0, "color=#" + Integer.toHexString(color));
    }

    @Inject(method = "item(Lnet/minecraft/world/item/ItemStack;II)V", at = @At("HEAD"), remap = false)
    private void universalutilitybelt$traceItem(ItemStack stack, int x, int y, CallbackInfo ci) {
        String item = stack.isEmpty() ? "empty"
                : BuiltInRegistries.ITEM.getKey(stack.getItem()) + " x" + stack.getCount();
        NeoForgeScreenVisualDebugTracker.recordDraw((GuiGraphicsExtractor) (Object) this,
                "item", x, y, 16, 16, item);
    }
}
