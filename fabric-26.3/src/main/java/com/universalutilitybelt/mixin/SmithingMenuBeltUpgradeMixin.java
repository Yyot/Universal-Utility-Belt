package com.universalutilitybelt.mixin;

import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.core.component.DataComponents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Enforce empty-belt upgrades and preserve the issuing belt identity through smithing. */
@Mixin(SmithingMenu.class)
public abstract class SmithingMenuBeltUpgradeMixin {
    private ItemCombinerMenuAccessor universalutilitybelt$accessor() {
        return (ItemCombinerMenuAccessor) (Object) this;
    }

    @Inject(method = "createResult", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$hideUpgradeForNonEmptyBelt(CallbackInfo ci) {
        ItemCombinerMenuAccessor accessor = this.universalutilitybelt$accessor();
        Container inputSlots = accessor.universalutilitybelt$getInputSlots();
        ResultContainer resultSlots = accessor.universalutilitybelt$getResultSlots();
        Player player = accessor.universalutilitybelt$getPlayer();

        ItemStack base = inputSlots.getItem(1);
        if (base.getItem() instanceof UtilityBeltItem
                && !UtilityBeltItem.getInventory(base).isEmpty()) {
            resultSlots.setItem(0, ItemStack.EMPTY);
            SmithingMenu menu = (SmithingMenu) (Object) this;
            int resultSlot = menu.getResultSlot();
            menu.setRemoteSlot(resultSlot, ItemStack.EMPTY);
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(
                        menu.containerId, menu.incrementStateId(), resultSlot, ItemStack.EMPTY));
            }
            ci.cancel();
        }
    }

    @Inject(method = "createResult", at = @At("TAIL"), remap = false)
    private void universalutilitybelt$preserveBeltDataOnSmithingUpgrade(CallbackInfo ci) {
        ItemCombinerMenuAccessor accessor = this.universalutilitybelt$accessor();
        Container inputSlots = accessor.universalutilitybelt$getInputSlots();
        ResultContainer resultSlots = accessor.universalutilitybelt$getResultSlots();
        Player player = accessor.universalutilitybelt$getPlayer();

        ItemStack base = inputSlots.getItem(1);
        ItemStack result = resultSlots.getItem(0);
        if (!(base.getItem() instanceof UtilityBeltItem)
                || !(result.getItem() instanceof UtilityBeltItem)) return;

        ItemContainerContents contents = base.get(DataComponents.CONTAINER);
        if (contents == null) result.remove(DataComponents.CONTAINER);
        else result.set(DataComponents.CONTAINER, contents);

        CustomData metadata = base.get(DataComponents.CUSTOM_DATA);
        if (metadata == null) result.remove(DataComponents.CUSTOM_DATA);
        else result.set(DataComponents.CUSTOM_DATA, metadata);

        // Re-publish the modified result so its issuing-belt identity reaches the client.
        SmithingMenu menu = (SmithingMenu) (Object) this;
        int resultSlot = menu.getResultSlot();
        ItemStack resultCopy = result.copy();
        resultSlots.setItem(0, resultCopy);
        menu.setRemoteSlot(resultSlot, resultCopy);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(
                    menu.containerId, menu.incrementStateId(), resultSlot, resultCopy));
        }
    }
}
