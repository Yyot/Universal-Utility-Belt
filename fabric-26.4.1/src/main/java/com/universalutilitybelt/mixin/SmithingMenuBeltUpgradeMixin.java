package com.universalutilitybelt.mixin;

import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Enforce empty-belt upgrades and carry the belt identity through the smithing result. */
@Mixin(SmithingMenu.class)
public abstract class SmithingMenuBeltUpgradeMixin {
    @Shadow @Final protected Container inputSlots;
    @Shadow @Final protected ResultContainer resultSlots;

    @Inject(method = "slotsChanged", at = @At("TAIL"), remap = false)
    private void universalutilitybelt$hideUpgradeForNonEmptyBelt(Container changed, CallbackInfo ci) {
        ItemStack base = this.inputSlots.getItem(1);
        if (base.getItem() instanceof UtilityBeltItem
                && !UtilityBeltItem.getInventory(base).isEmpty()) {
            this.resultSlots.setItem(0, ItemStack.EMPTY);
        }
    }

    @Inject(method = "onTake", at = @At("HEAD"), remap = false)
    private void universalutilitybelt$preserveBeltDataOnSmithingUpgrade(
            Player player, ItemStack craftedStack, CallbackInfo ci) {
        ItemStack base = this.inputSlots.getItem(1);
        if (!(base.getItem() instanceof UtilityBeltItem)
                || !(craftedStack.getItem() instanceof UtilityBeltItem)
                || !UtilityBeltItem.getInventory(base).isEmpty()) return;

        ItemContainerContents contents = base.get(DataComponents.CONTAINER);
        if (contents == null) craftedStack.remove(DataComponents.CONTAINER);
        else craftedStack.set(DataComponents.CONTAINER, contents);

        CustomData metadata = base.get(DataComponents.CUSTOM_DATA);
        if (metadata == null) craftedStack.remove(DataComponents.CUSTOM_DATA);
        else craftedStack.set(DataComponents.CUSTOM_DATA, metadata);

        if (player instanceof ServerPlayer serverPlayer) {
            UniversalUtilityBelt.onBeltUpgradeCrafted(serverPlayer, base, craftedStack);
        }
    }
}
