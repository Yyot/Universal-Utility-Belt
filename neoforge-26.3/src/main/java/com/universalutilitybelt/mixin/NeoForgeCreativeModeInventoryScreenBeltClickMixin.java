package com.universalutilitybelt.mixin;

import com.universalutilitybelt.NeoForgeContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cancels belt interactions at the creative screen's own click entry point. */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class NeoForgeCreativeModeInventoryScreenBeltClickMixin {
    @Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$blockCreativeBeltClick(
            SlotWidget slotWidget, int button, int slotAction, ContainerInput clickType, CallbackInfo ci) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !player.isCreative()) return;

        ItemStack carried = player.containerMenu.getCarried();
        boolean beltOnCursor = !carried.isEmpty() && carried.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem;
        Slot slot = slotWidget == null ? null : slotWidget.slot();
        boolean clickedBelt = slot != null && !slot.getItem().isEmpty()
                && slot.getItem().getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem;
        if (beltOnCursor || clickedBelt) ci.cancel();
    }
}
