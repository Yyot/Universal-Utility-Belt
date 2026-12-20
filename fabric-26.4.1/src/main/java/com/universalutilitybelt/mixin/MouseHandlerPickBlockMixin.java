package com.universalutilitybelt.mixin;

import com.universalutilitybelt.network.RecoverCachedForPickPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Defers vanilla middle-click/Pick Block until the server has restored any
 * borrowed tool and its displaced hotbar stack.
 */
@Mixin(MouseHandler.class)
abstract class MouseHandlerPickBlockMixin {
    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void universalutilitybelt$restoreCacheBeforePickBlock(
            long window, MouseButtonInfo buttonInfo, int action, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (!client.options.keyPickItem.matchesMouse(buttonInfo) || action != 1 || client.player == null || client.gui.screen() != null\n                || !ClientPlayNetworking.canSend(RecoverCachedForPickPayload.TYPE)) return;
        ClientPlayNetworking.send(new RecoverCachedForPickPayload());
        ci.cancel();
    }
}