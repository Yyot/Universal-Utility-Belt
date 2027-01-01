package com.universalutilitybelt.mixin;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ResultContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Accesses smithing input/result/player state on the superclass that actually
 * declares these fields. SmithingMenu inherits them; it does not declare them.
 */
@Mixin(ItemCombinerMenu.class)
public interface ItemCombinerMenuAccessor {
    @Accessor("inputSlots")
    Container universalutilitybelt$getInputSlots();

    @Accessor("resultSlots")
    ResultContainer universalutilitybelt$getResultSlots();

    @Accessor("player")
    Player universalutilitybelt$getPlayer();
}
