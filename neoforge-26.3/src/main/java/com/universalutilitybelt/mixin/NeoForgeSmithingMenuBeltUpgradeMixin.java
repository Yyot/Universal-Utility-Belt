package com.universalutilitybelt.mixin;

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
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Preserve stored belt contents and metadata through smithing upgrades. */
@Mixin(SmithingMenu.class)
public abstract class NeoForgeSmithingMenuBeltUpgradeMixin {
    private NeoForgeItemCombinerMenuAccessor universalutilitybelt$accessor() {
        return (NeoForgeItemCombinerMenuAccessor) (Object) this;
    }

    @Inject(method = "createResult", at = @At("TAIL"), remap = false)
    private void universalutilitybelt$preserveBeltDataOnSmithingUpgrade(CallbackInfo ci) {
        NeoForgeItemCombinerMenuAccessor accessor = this.universalutilitybelt$accessor();
        Container inputSlots = accessor.universalutilitybelt$getInputSlots();
        ResultContainer resultSlots = accessor.universalutilitybelt$getResultSlots();
        Player player = accessor.universalutilitybelt$getPlayer();

        ItemStack base = inputSlots.getItem(1);
        ItemStack result = resultSlots.getItem(0);
        if (!(base.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)
                || !(result.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)) return;

        ItemContainerContents contents = base.get(DataComponents.CONTAINER);
        if (contents == null) result.remove(DataComponents.CONTAINER);
        else result.set(DataComponents.CONTAINER, contents);

        CustomData metadata = base.get(DataComponents.CUSTOM_DATA);
        if (metadata == null) result.remove(DataComponents.CUSTOM_DATA);
        else result.set(DataComponents.CUSTOM_DATA, metadata);

        // Preserve the player's custom belt name as well as contents and identity.
        var customName = base.get(DataComponents.CUSTOM_NAME);
        if (customName == null) result.remove(DataComponents.CUSTOM_NAME);
        else result.set(DataComponents.CUSTOM_NAME, customName);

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