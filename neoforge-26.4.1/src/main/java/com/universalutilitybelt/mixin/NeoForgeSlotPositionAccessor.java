package com.universalutilitybelt.mixin;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Provides the supported Mixin route for updating vanilla's final slot
 * coordinates when the inventory's recipe-book layout changes.
 */
@Mixin(Slot.class)
public interface NeoForgeSlotPositionAccessor {
    @Mutable
    @Accessor("x")
    void universalutilitybelt$setX(int x);

    @Mutable
    @Accessor("y")
    void universalutilitybelt$setY(int y);
}
