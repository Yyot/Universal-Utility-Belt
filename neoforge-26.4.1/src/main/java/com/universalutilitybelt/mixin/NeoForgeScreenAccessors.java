package com.universalutilitybelt.mixin;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(AbstractContainerScreen.class)
interface NeoForgeContainerScreenAccess {
 @Accessor("leftPos") int universalutilitybelt$left();
 @Accessor("topPos") int universalutilitybelt$top();
 @Accessor("hoveredSlot") Slot universalutilitybelt$getHoveredSlot();
 @Invoker("updateSlotWidgets") void universalutilitybelt$refreshWidgets();
}
@Mixin(Slot.class)
interface NeoForgeSlotPositionAccess {
 @Mutable @Accessor("x") void universalutilitybelt$setX(int x);
 @Mutable @Accessor("y") void universalutilitybelt$setY(int y);
}
@Mixin(net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen.class)
interface NeoForgeRecipeBookAccess {
 @Accessor("recipeBookComponent") net.minecraft.client.gui.screens.recipebook.RecipeBookComponent<?> universalutilitybelt$recipeBook();
}
