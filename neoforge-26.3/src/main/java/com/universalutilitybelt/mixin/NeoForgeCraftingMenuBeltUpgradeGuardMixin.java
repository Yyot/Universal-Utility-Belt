package com.universalutilitybelt.mixin;

import org.spongepowered.asm.mixin.Mixin;
import net.minecraft.world.inventory.CraftingMenu;

/** Intentionally empty: filled utility belts are allowed in tier-upgrade recipes. */
@Mixin(CraftingMenu.class)
public abstract class NeoForgeCraftingMenuBeltUpgradeGuardMixin {
}
