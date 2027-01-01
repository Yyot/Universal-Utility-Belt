package com.universalutilitybelt.mixin;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ResultContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Accesses smithing state declared by ItemCombinerMenu. */
@Mixin(ItemCombinerMenu.class)
public interface NeoForgeItemCombinerMenuAccessor {
    @Accessor("inputSlots")
    Container universalutilitybelt$getInputSlots();

    @Accessor("resultSlots")
    ResultContainer universalutilitybelt$getResultSlots();

    @Accessor("player")
    Player universalutilitybelt$getPlayer();
}