package com.universalutilitybelt.mixin;

import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Server/client menu-level backstop for creative belt interactions.
 * The client screen guard prevents the GUI action; this guard ensures a
 * submitted menu click cannot mutate a belt if it reaches menu processing.
 */
@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuCreativeBeltClickMixin {
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$blockCreativeBeltClick(
            int slotId, int button, ContainerInput clickType, Player player, CallbackInfo ci) {
        if (!player.isCreative()) return;

        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        ItemStack carried = menu.getCarried();
        if (!carried.isEmpty() && carried.getItem() instanceof UtilityBeltItem) {
            ci.cancel();
            return;
        }

        if (slotId >= 0 && slotId < menu.slots.size()) {
            Slot slot = menu.slots.get(slotId);
            ItemStack clicked = slot.getItem();
            if (!clicked.isEmpty() && clicked.getItem() instanceof UtilityBeltItem) {
                ci.cancel();
            }
        }
    }
}
