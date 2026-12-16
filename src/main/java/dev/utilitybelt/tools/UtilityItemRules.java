package dev.utilitybelt.tools;

import net.minecraft.world.item.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Locale;

/**
 * Conservative default allowlist. Combat, armor, food and potion items are rejected.
 * Modded tools can be admitted by adding their registry path to the allowlist config later.
 */
public final class UtilityItemRules {
    private UtilityItemRules() {}

    public static boolean isAllowed(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Item item = stack.getItem();

        if (item instanceof SwordItem || item instanceof BowItem || item instanceof CrossbowItem
                || item instanceof TridentItem || item instanceof ShieldItem
                || item instanceof ArmorItem || item instanceof ProjectileWeaponItem) return false;

        if (item instanceof FoodOnAStickItem || item.getFoodProperties(stack, null) != null) return false;

        String id = BuiltInRegistries.ITEM.getKey(item).getPath().toLowerCase(Locale.ROOT);
        if (id.contains("sword") || id.contains("bow") || id.contains("crossbow")
                || id.contains("trident") || id.contains("shield") || id.contains("helmet")
                || id.contains("chestplate") || id.contains("leggings") || id.contains("boots")
                || id.contains("potion") || id.contains("splash_potion")
                || id.contains("lingering_potion")) return false;

        return item instanceof DiggerItem || item instanceof ShearsItem
                || item instanceof FishingRodItem || item instanceof FlintAndSteelItem
                || item instanceof BrushItem || item instanceof SpyglassItem
                || item instanceof BucketItem || item instanceof LeadItem
                || item instanceof NameTagItem;
    }

    public static boolean isToolForBlock(ItemStack stack, BlockState state) {
        if (stack.isEmpty() || state == null) return false;
        if (stack.isCorrectToolForDrops(state)) return true;
        String block = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        String item = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if ((block.endsWith("_log") || block.endsWith("_wood") || block.endsWith("_stem"))
                && item.endsWith("_axe")) return true;
        if ((block.contains("leaves") || block.contains("cobweb")) && item.equals("shears")) return true;
        if ((block.contains("dirt") || block.contains("sand") || block.contains("gravel"))
                && item.endsWith("_shovel")) return true;
        if ((block.contains("crop") || block.contains("wheat") || block.contains("carrots")
                || block.contains("potatoes")) && item.endsWith("_hoe")) return true;
        return false;
    }
}
