package com.universalutilitybelt.mixin;

import com.universalutilitybelt.client.PlacementLatch;
import com.universalutilitybelt.network.RecoverCachedForPickPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.input.MouseButtonEvent;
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
    @Inject(method = "onButton", at = @At("HEAD"))
    private void universalutilitybelt$clearPlacementLatchOnRelease(
            long window, MouseButtonInfo buttonInfo, int action, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (action == 0 && client.options.keyUse.matchesMouse(new MouseButtonEvent(0.0, 0.0, buttonInfo))) {
            PlacementLatch.placed = false;
        }
    }

    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void universalutilitybelt$restoreCacheBeforePickBlock(
            long window, MouseButtonInfo buttonInfo, int action, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (!client.options.keyPickItem.matchesMouse(new MouseButtonEvent(0.0, 0.0, buttonInfo)) || action != 1 || client.player == null || client.gui.screen() != null
                || !ClientPlayNetworking.canSend(RecoverCachedForPickPayload.TYPE)) return;
        // Only a held borrowed tool needs recovering; otherwise vanilla keeps this click.
        var data = client.player.getMainHandItem().get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (data == null || data.copyTag().getString("universalutilitybelt_borrowed_id").orElse("").isEmpty()) return;
        ClientPlayNetworking.send(new RecoverCachedForPickPayload());
        ci.cancel();
    }
}
