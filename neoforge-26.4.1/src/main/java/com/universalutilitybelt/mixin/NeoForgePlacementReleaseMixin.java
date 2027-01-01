package com.universalutilitybelt.mixin;

import com.universalutilitybelt.client.PlacementLatch;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clears the placement latch every tick the use button is up, whatever else is disabled. */
@Mixin(Minecraft.class)
public abstract class NeoForgePlacementReleaseMixin {
    @Inject(method = "tick", at = @At("HEAD"), remap = false, require = 1)
    private void universalutilitybelt$releasePlacementLatch(CallbackInfo ci) {
        if (!((Minecraft) (Object) this).options.keyUse.isDown()) PlacementLatch.placed = false;
    }
}
