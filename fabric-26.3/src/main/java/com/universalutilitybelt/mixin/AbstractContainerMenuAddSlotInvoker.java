package com.universalutilitybelt.mixin;

import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractContainerMenu.class)
public interface AbstractContainerMenuAddSlotInvoker {
    @Accessor("slots") NonNullList<Slot> universalutilitybelt$getSlots();
    @Invoker("addSlot") Slot universalutilitybelt$invokeAddSlot(Slot slot);
    @Invoker("moveItemStackTo")
    boolean universalutilitybelt$invokeMoveItemStackTo(net.minecraft.world.item.ItemStack stack,
            int startIndex, int endIndex, boolean reverseDirection);
}
