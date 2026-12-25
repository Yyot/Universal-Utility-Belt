package com.universalutilitybelt.mixin;

import com.universalutilitybelt.NeoForgeContent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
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
 * Preserve the mutable belt contents and its persistent identity when an
 * upgrade recipe replaces one belt tier with another. The borrowed-tool
 * manager resolves returns by this identity, so copying it keeps outstanding
 * loans attached to the upgraded belt instead of a stale stack.
 */
@Mixin(ResultSlot.class)
public abstract class NeoForgeCraftingResultSlotBeltUpgradeMixin {
    @Shadow @Final private CraftingContainer craftSlots;

    @Inject(method = "onTake", at = @At("HEAD"), remap = false)
    private void universalutilitybelt$preserveBeltDataOnUpgrade(
            Player player, ItemStack craftedStack, CallbackInfo ci) {
        if (!(craftedStack.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)) return;

        for (int i = 0; i < this.craftSlots.getContainerSize(); i++) {
            ItemStack ingredient = this.craftSlots.getItem(i);
            if (ingredient.isEmpty()
                    || !(ingredient.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)
                    || ingredient.getItem() == craftedStack.getItem()) continue;

            ItemContainerContents contents = ingredient.get(DataComponents.CONTAINER);
            if (contents == null) craftedStack.remove(DataComponents.CONTAINER);
            else craftedStack.set(DataComponents.CONTAINER, contents);

            CustomData metadata = ingredient.get(DataComponents.CUSTOM_DATA);
            if (metadata == null) craftedStack.remove(DataComponents.CUSTOM_DATA);
            else craftedStack.set(DataComponents.CUSTOM_DATA, metadata);

            // NeoForge loan records store the issuing belt UUID, not a mutable
            // stack reference. Copying CUSTOM_DATA carries that UUID forward.
            if (player instanceof ServerPlayer) {
                // The manager will find the upgraded belt by the copied identity.
            }
            return;
        }
    }
}
