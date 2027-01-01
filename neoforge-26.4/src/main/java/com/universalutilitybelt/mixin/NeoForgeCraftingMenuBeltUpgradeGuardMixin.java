package com.universalutilitybelt.mixin;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeContent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Prevents crafting-table tier upgrades unless the source belt is empty. */
@Mixin(CraftingMenu.class)
public abstract class NeoForgeCraftingMenuBeltUpgradeGuardMixin {
    @Inject(method = "slotChangedCraftingGrid", at = @At("TAIL"), remap = false)
    private static void universalutilitybelt$requireEmptyBeltForCraftingUpgrade(
            AbstractContainerMenu menu, ServerLevel level, Player player,
            CraftingContainer craftSlots, ResultContainer resultSlots,
            RecipeHolder<CraftingRecipe> recipeHint, CallbackInfo ci) {
        ItemStack result = resultSlots.getItem(0);
        if (result.isEmpty() || !(result.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)) return;

        for (int i = 0; i < craftSlots.getContainerSize(); i++) {
            ItemStack ingredient = craftSlots.getItem(i);
            if (ingredient.isEmpty() || !(ingredient.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)
                    || new NeoForgeBeltInventory(ingredient).isEmpty()) continue;

            resultSlots.setItem(0, ItemStack.EMPTY);
            menu.setRemoteSlot(0, ItemStack.EMPTY);
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(
                        menu.containerId, menu.incrementStateId(), 0, ItemStack.EMPTY));
                serverPlayer.sendSystemMessage(Component.translatable(
                        "message.universalutilitybelt.upgrade_requires_empty_belt"), true);
            }
            return;
        }
    }
}