package com.universalutilitybelt.mixin;

import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Upgrade recipes must not consume or carry items stored inside a belt. */
@Mixin(CraftingMenu.class)
public abstract class CraftingMenuBeltUpgradeGuardMixin {
    @Shadow @Final protected CraftingContainer craftSlots;
    @Shadow @Final protected ResultContainer resultSlots;

    @Inject(method = "slotsChanged", at = @At("TAIL"), remap = false)
    private void universalutilitybelt$hideUpgradeForNonEmptyBelt(Container changed, CallbackInfo ci) {
        if (changed != this.craftSlots) return;
        for (int i = 0; i < this.craftSlots.getContainerSize(); i++) {
            ItemStack stack = this.craftSlots.getItem(i);
            if (stack.getItem() instanceof UtilityBeltItem
                    && !UtilityBeltItem.getInventory(stack).isEmpty()) {
                this.resultSlots.setItem(0, ItemStack.EMPTY);
                return;
            }
        }
    }
}
