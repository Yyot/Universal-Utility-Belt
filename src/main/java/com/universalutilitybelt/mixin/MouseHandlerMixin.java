package com.universalutilitybelt.mixin;

import com.universalutilitybelt.client.BeltHud;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Captures left-button state for HUD dragging.
 * Minecraft 26.4 no longer exposes a public MouseHandler.isLeftPressed() poll.
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "onButton", at = @At("HEAD"))
    private void universalutilitybelt$trackLeftMouse(long window, MouseButtonInfo buttonInfo,
                                                      int action, CallbackInfo ci) {
        if (buttonInfo.button() == 0) {
            // SDL mouse button actions: 1 = pressed, 0 = released.
            BeltHud.setLeftMouseDown(action == 1);
        }
    }
}
