package com.universalutilitybelt.mixin;

import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.server.level.ServerPlayer;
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
 * Prevents vanilla's independent menu-click transaction from inserting an
 * actively borrowed tool into a different belt after the custom return
 * request has been rejected. The custom payload remains responsible for a
 * successful return to the issuing belt.
 */
@Mixin(AbstractContainerMenu.class)
public abstract class BorrowedToolBeltClickGuardMixin {
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$blockVanillaBorrowedToolDeposit(
            int slotId, int button, ContainerInput clickType, Player player, CallbackInfo ci) {
        if (!(player instanceof ServerPlayer serverPlayer) || slotId < 0) return;

        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        if (slotId >= menu.slots.size()) return;

        ItemStack carried = menu.getCarried();
        if (carried.isEmpty() || !(menu.slots.get(slotId).getItem().getItem() instanceof UtilityBeltItem)
                || !UniversalUtilityBelt.hasActiveBorrowedLoan(serverPlayer, carried)) return;

        UniversalUtilityBelt.LOGGER.warn(
                "[Belt/ReturnDiag] BLOCKED vanilla_menu_click reason=active_borrowed_tool_on_wrong_transaction slot={} trackingPresent={} targetBelt={}",
                slotId, UniversalUtilityBelt.isBorrowedToolStack(carried),
                UniversalUtilityBelt.describeBeltIdentityForDiagnostics(menu.slots.get(slotId).getItem()));
        ci.cancel();
    }
}
