package com.universalutilitybelt.mixin;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeContent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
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

/** Enforce empty-belt upgrades and preserve the issuing belt identity through smithing. */
@Mixin(SmithingMenu.class)
public abstract class NeoForgeSmithingMenuBeltUpgradeMixin {
    @Shadow @Final protected Container inputSlots;
    @Shadow @Final protected ResultContainer resultSlots;
    @Shadow @Final protected Player player;

    @Inject(method = "createResult", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$hideUpgradeForNonEmptyBelt(CallbackInfo ci) {
        ItemStack base = this.inputSlots.getItem(1);
        if (base.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem
                && !new NeoForgeBeltInventory(base).isEmpty()) {
            this.resultSlots.setItem(0, ItemStack.EMPTY);
            SmithingMenu menu = (SmithingMenu) (Object) this;
            int resultSlot = menu.getResultSlot();
            menu.setRemoteSlot(resultSlot, ItemStack.EMPTY);
            if (this.player instanceof ServerPlayer serverPlayer) {
                serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(
                        menu.containerId, menu.incrementStateId(), resultSlot, ItemStack.EMPTY));
            }
            ci.cancel();
        }
    }

    @Inject(method = "createResult", at = @At("TAIL"), remap = false)
    private void universalutilitybelt$preserveBeltDataOnSmithingUpgrade(CallbackInfo ci) {
        ItemStack base = this.inputSlots.getItem(1);
        ItemStack result = this.resultSlots.getItem(0);
        if (!(base.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)
                || !(result.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)) return;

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
        this.resultSlots.setItem(0, resultCopy);
        menu.setRemoteSlot(resultSlot, resultCopy);
        if (this.player instanceof ServerPlayer serverPlayer) {
            serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(
                    menu.containerId, menu.incrementStateId(), resultSlot, resultCopy));
        }
    }
}
