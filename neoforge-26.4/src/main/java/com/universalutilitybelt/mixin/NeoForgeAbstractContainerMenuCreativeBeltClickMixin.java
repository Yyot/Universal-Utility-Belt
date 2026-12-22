package com.universalutilitybelt.mixin;

import com.universalutilitybelt.NeoForgeContent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Server/client menu-level backstop for creative belt interactions. */
@Mixin(AbstractContainerMenu.class)
public abstract class NeoForgeAbstractContainerMenuCreativeBeltClickMixin {
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$blockCreativeBeltClick(
            int slotId, int button, ContainerInput clickType, Player player, CallbackInfo ci) {
        if (!player.isCreative()) return;
        AbstractContainerMenu menu = (AbstractContainerMenu)(Object)this;
        ItemStack carried = menu.getCarried();
        if (!carried.isEmpty() && carried.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) {
            ci.cancel();
            return;
        }
        if (slotId >= 0 && slotId < menu.slots.size()) {
            ItemStack clicked = menu.slots.get(slotId).getItem();
            if (!clicked.isEmpty() && clicked.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)
                ci.cancel();
        }
    }
}