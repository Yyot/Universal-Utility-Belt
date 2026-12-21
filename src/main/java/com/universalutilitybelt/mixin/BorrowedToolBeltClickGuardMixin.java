package com.universalutilitybelt.mixin;

import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cancels vanilla's independent menu-click transaction whenever an actively
 * borrowed tool is carried over any belt slot. This is intentional for both
 * the issuing belt and a different belt: the custom server-side return request
 * owns successful returns to the issuing belt, while vanilla must never
 * independently deposit a borrowed stack. The separate return path validates
 * the issuing belt identity and restores the displaced hotbar stack.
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
                "[Belt/ReturnDiag] BLOCKED vanilla_menu_click reason=active_borrowed_tool_requires_custom_return slot={} trackingPresent={} targetBelt={}",
                slotId, UniversalUtilityBelt.isBorrowedToolStack(carried),
                menu.slots.get(slotId).getItem().getItem());
        ci.cancel();
    }
}
