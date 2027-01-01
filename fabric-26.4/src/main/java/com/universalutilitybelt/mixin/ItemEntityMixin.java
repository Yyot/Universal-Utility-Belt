package com.universalutilitybelt.mixin;

import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Intercepts the inventory insertion performed by a ground-item pickup.
 * Only the newly collected stack is offered to the belt cache; pre-existing
 * inventory stacks are never scanned or moved.
 */
@Mixin(ItemEntity.class)
abstract class ItemEntityMixin {
    @Redirect(
            method = "playerTouch",
            remap = false,
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z"
            )
    )
    private boolean universalutilitybelt$prioritizeCachedStack(
            Inventory inventory, ItemStack pickup, Player player
    ) {
        if (player instanceof ServerPlayer serverPlayer) {
            UniversalUtilityBelt.routePickupIntoCachedStacks(serverPlayer, pickup);
        }

        // If the cache consumed the whole pickup, report success to vanilla.
        // Otherwise vanilla handles the untouched remainder normally.
        return pickup.isEmpty() || inventory.add(pickup);
    }
}
