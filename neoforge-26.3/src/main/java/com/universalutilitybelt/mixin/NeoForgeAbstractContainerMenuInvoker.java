package com.universalutilitybelt.mixin;

import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exposes the inherited slot-registration method to inventory-menu mixins. */
@Mixin(AbstractContainerMenu.class)
public interface NeoForgeAbstractContainerMenuInvoker {
    /** Reads the slot list declared by AbstractContainerMenu (not InventoryMenu). */
    @Accessor("slots")
    NonNullList<Slot> universalutilitybelt$getSlots();

    @Invoker("addSlot")
    Slot universalutilitybelt$invokeAddSlot(Slot slot);

    /** Invokes the protected stack-transfer helper declared by AbstractContainerMenu. */
    @Invoker("moveItemStackTo")
    boolean universalutilitybelt$invokeMoveItemStackTo(net.minecraft.world.item.ItemStack stack,
            int startIndex, int endIndex, boolean reverseDirection);
}
