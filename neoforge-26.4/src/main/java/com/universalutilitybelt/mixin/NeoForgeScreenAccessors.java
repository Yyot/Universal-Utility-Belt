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
interface NeoForgeContainerScreenAccess {
    @Accessor("leftPos") int universalutilitybelt$left();
    @Accessor("topPos") int universalutilitybelt$top();
    @Accessor("menu") AbstractContainerMenu universalutilitybelt$menu();
    @Invoker("updateSlotWidgets") void universalutilitybelt$refreshWidgets();

    default Slot universalutilitybelt$getHoveredSlot() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.getWindow() == null) return null;
        double mx = client.mouseHandler.getScaledXPos(client.getWindow());
        double my = client.mouseHandler.getScaledYPos(client.getWindow());
        for (Slot slot : universalutilitybelt$menu().slots) {
            if (slot.isActive() && mx >= universalutilitybelt$left() + slot.x
                    && mx < universalutilitybelt$left() + slot.x + 16
                    && my >= universalutilitybelt$top() + slot.y
                    && my < universalutilitybelt$top() + slot.y + 16) return slot;
        }
        return null;
    }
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