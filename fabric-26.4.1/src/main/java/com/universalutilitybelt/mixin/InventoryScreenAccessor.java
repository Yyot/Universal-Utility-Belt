package com.universalutilitybelt.mixin;

import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes the vanilla recipe-book visibility state without changing its layout. */
@Mixin(InventoryScreen.class)
public interface InventoryScreenAccessor {
    @Accessor("recipeBookComponent")
    RecipeBookComponent universalutilitybelt$recipeBookComponent();
}
