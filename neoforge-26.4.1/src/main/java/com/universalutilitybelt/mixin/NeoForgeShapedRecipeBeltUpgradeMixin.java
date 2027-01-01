package com.universalutilitybelt.mixin;

import com.universalutilitybelt.NeoForgeContent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapedRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Puts the old belt's data on a tier upgrade as soon as the result is made, so it
 * survives shift-clicking and the Crafter, which do not go through a plain result take.
 */
@Mixin(ShapedRecipe.class)
public abstract class NeoForgeShapedRecipeBeltUpgradeMixin {
    @Inject(method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("RETURN"), remap = false, require = 1)
    private void universalutilitybelt$keepBeltData(CraftingInput input, CallbackInfoReturnable<ItemStack> cir) {
        ItemStack result = cir.getReturnValue();
        if (!(result.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)) return;

        for (int i = 0; i < input.size(); i++) {
            ItemStack old = input.getItem(i);
            if (!(old.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) || old.getItem() == result.getItem()) continue;

            ItemContainerContents contents = old.get(DataComponents.CONTAINER);
            if (contents != null) result.set(DataComponents.CONTAINER, contents);
            CustomData data = old.get(DataComponents.CUSTOM_DATA);
            if (data != null) result.set(DataComponents.CUSTOM_DATA, data);
            var name = old.get(DataComponents.CUSTOM_NAME);
            if (name != null) result.set(DataComponents.CUSTOM_NAME, name);
            return;
        }
    }
}
