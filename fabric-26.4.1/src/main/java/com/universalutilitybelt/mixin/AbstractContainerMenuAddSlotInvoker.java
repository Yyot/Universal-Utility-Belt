package com.universalutilitybelt.mixin;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exposes the inherited slot-registration method to inventory-menu mixins. */
@Mixin(AbstractContainerMenu.class)
public interface AbstractContainerMenuAddSlotInvoker {
    @Invoker("addSlot")
    Slot universalutilitybelt$invokeAddSlot(Slot slot);
}
