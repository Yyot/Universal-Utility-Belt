package com.universalutilitybelt.mixin;

import com.universalutilitybelt.NeoForgeBorrowedToolManager;
import com.universalutilitybelt.menu.NeoForgeBeltPouchMenuSlot;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A borrowed cursor stack must return to its issuing pouch, never a clicked rail slot. */
@Mixin(AbstractContainerMenu.class)
public abstract class NeoForgeAbstractContainerMenuBorrowedCursorReturnMixin {
    @Shadow @Final public NonNullList<Slot> slots;

    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$returnBorrowedCursorToOriginalPouch(
            int slotId, int button, ContainerInput input, Player player, CallbackInfo ci) {
        if (!(player instanceof ServerPlayer serverPlayer)
                || slotId < 0 || slotId >= this.slots.size()) return;
        Slot target = this.slots.get(slotId);
        if (!(target instanceof NeoForgeBeltPouchMenuSlot) || !target.isActive()) return;

        ItemStack carried = ((AbstractContainerMenu) (Object) this).getCarried();
        if (!NeoForgeBorrowedToolManager.isBorrowedToolStack(carried)) return;
        if (!NeoForgeBorrowedToolManager.returnBorrowedCursor(serverPlayer, carried)) {
            serverPlayer.sendSystemMessage(Component.literal(
                    "This borrowed tool has no active return record."), true);
        }
        ci.cancel();
    }
}
