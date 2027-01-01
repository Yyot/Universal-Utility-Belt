package com.universalutilitybelt.mixin;

import com.universalutilitybelt.client.PlacementLatch;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While a placement is latched, held-button repeats must not reach a belt tool. */
@Mixin(MultiPlayerGameMode.class)
public abstract class NeoForgeBlockPlacementLatchMixin {

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$beforeUse(LocalPlayer player, InteractionHand hand, BlockHitResult hit,
            CallbackInfoReturnable<InteractionResult> cir) {
        // Held-button repeats after a placement must not reach a belt tool.
        if (PlacementLatch.placed && !(player.getItemInHand(hand).getItem() instanceof BlockItem)) cir.setReturnValue(InteractionResult.PASS);
    }
}
