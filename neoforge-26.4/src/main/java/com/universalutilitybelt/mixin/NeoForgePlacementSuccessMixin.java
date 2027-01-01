package com.universalutilitybelt.mixin;

import com.universalutilitybelt.client.PlacementLatch;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Latches only when BlockItem.placeBlock reports that the world accepted the placement. */
@Mixin(BlockItem.class)
public abstract class NeoForgePlacementSuccessMixin {
    @Inject(method = "placeBlock", at = @At("RETURN"), remap = false, require = 1)
    private void universalutilitybelt$latchSuccessfulPlacement(BlockPlaceContext context,
            BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && context.getLevel().isClientSide()
                && context.getPlayer() == Minecraft.getInstance().player) PlacementLatch.placed = true;
    }
}
