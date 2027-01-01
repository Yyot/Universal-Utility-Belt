package com.universalutilitybelt.mixin;

import net.minecraft.world.inventory.CraftingMenu;
import org.spongepowered.asm.mixin.Mixin;

/** Intentionally empty: filled utility belts are allowed in tier-upgrade recipes. */
@Mixin(CraftingMenu.class)
public abstract class NeoForgeCraftingMenuBeltUpgradeGuardMixin {
}
