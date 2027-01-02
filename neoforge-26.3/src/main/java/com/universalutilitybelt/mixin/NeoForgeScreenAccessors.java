package com.universalutilitybelt.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(AbstractContainerScreen.class)
abstract class NeoForgeContainerScreenAccess {
 @Accessor("leftPos") public abstract int universalutilitybelt$left();
 @Accessor("topPos") public abstract int universalutilitybelt$top();
 @Accessor("menu") public abstract AbstractContainerMenu universalutilitybelt$menu();
 @Invoker("updateSlotWidgets") public abstract void universalutilitybelt$refreshWidgets();
 public Slot universalutilitybelt$getHoveredSlot() {
  Minecraft client=Minecraft.getInstance();
  if(client==null||client.getWindow()==null)return null;
  double mx=client.mouseHandler.getScaledXPos(client.getWindow());
  double my=client.mouseHandler.getScaledYPos(client.getWindow());
  for(Slot slot:universalutilitybelt$menu().slots)
   if(slot.isActive()&&mx>=universalutilitybelt$left()+slot.x&&mx<universalutilitybelt$left()+slot.x+16
      &&my>=universalutilitybelt$top()+slot.y&&my<universalutilitybelt$top()+slot.y+16)return slot;
  return null;
 }
}
@Mixin(Slot.class)
abstract class NeoForgeSlotPositionAccess {
 @Mutable @Accessor("x") public abstract void universalutilitybelt$setX(int x);
 @Mutable @Accessor("y") public abstract void universalutilitybelt$setY(int y);
}
@Mixin(net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen.class)
abstract class NeoForgeRecipeBookAccess {
 @Accessor("recipeBookComponent") public abstract net.minecraft.client.gui.screens.recipebook.RecipeBookComponent<?> universalutilitybelt$recipeBook();
}
