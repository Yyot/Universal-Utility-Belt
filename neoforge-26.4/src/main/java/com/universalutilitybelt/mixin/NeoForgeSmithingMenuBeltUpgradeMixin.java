package com.universalutilitybelt.mixin;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeContent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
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
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Preserve belt identity through smithing upgrades, but require an empty belt. */
@Mixin(SmithingMenu.class)
public abstract class NeoForgeSmithingMenuBeltUpgradeMixin {
    private NeoForgeNeoForgeItemCombinerMenuAccessor universalutilitybelt$accessor() {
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

        if (!new NeoForgeBeltInventory(base).isEmpty()) {
            resultSlots.setItem(0, ItemStack.EMPTY);
            SmithingMenu menu = (SmithingMenu) (Object) this;
            int resultSlot = menu.getResultSlot();
            menu.setRemoteSlot(resultSlot, ItemStack.EMPTY);
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(
                        menu.containerId, menu.incrementStateId(), resultSlot, ItemStack.EMPTY));
                serverPlayer.sendSystemMessage(Component.translatable(
                        "message.universalutilitybelt.upgrade_requires_empty_belt"), true);
            }
            return;
        }

        ItemContainerContents contents = base.get(DataComponents.CONTAINER);
        if (contents == null) result.remove(DataComponents.CONTAINER);
        else result.set(DataComponents.CONTAINER, contents);

        CustomData metadata = base.get(DataComponents.CUSTOM_DATA);
        if (metadata == null) result.remove(DataComponents.CUSTOM_DATA);
        else result.set(DataComponents.CUSTOM_DATA, metadata);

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