package com.universalutilitybelt.mixin;

import com.universalutilitybelt.item.UtilityBeltItem;
import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the belt's stored pouch data when a shaped tier-upgrade recipe creates
 * a different UtilityBeltItem. The vanilla shaped recipe remains unchanged;
 * only the actual crafted result receives the source belt's mutable data.
 */
@Mixin(ResultSlot.class)
public abstract class CraftingResultSlotBeltUpgradeMixin {
    @Shadow @Final private CraftingContainer craftSlots;

    @Inject(method = "onTake", at = @At("HEAD"), remap = false)
    private void universalutilitybelt$preserveBeltDataOnUpgrade(
            Player player, ItemStack craftedStack, CallbackInfo ci) {
        if (!(craftedStack.getItem() instanceof UtilityBeltItem)) return;

        for (int i = 0; i < this.craftSlots.getContainerSize(); i++) {
            ItemStack ingredient = this.craftSlots.getItem(i);
            if (ingredient.isEmpty() || !(ingredient.getItem() instanceof UtilityBeltItem)
                    || ingredient.getItem() == craftedStack.getItem()) continue;

            ItemContainerContents contents = ingredient.get(DataComponents.CONTAINER);
            if (contents == null) craftedStack.remove(DataComponents.CONTAINER);
            else craftedStack.set(DataComponents.CONTAINER, contents);

            CustomData metadata = ingredient.get(DataComponents.CUSTOM_DATA);
            if (metadata == null) craftedStack.remove(DataComponents.CUSTOM_DATA);
            else craftedStack.set(DataComponents.CUSTOM_DATA, metadata);

            // Move any outstanding loan association along with the copied
            // container data. This prevents an upgrade from returning borrowed
            // tools to a stale pre-upgrade stack or another equipped belt.
            if (player instanceof ServerPlayer serverPlayer) {
                UniversalUtilityBelt.onBeltUpgradeCrafted(serverPlayer, ingredient, craftedStack);
            }
            return;
        }
    }
}
