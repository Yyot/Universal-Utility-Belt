package com.universalutilitybelt.client.compat;

import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.item.UtilityBeltItem;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.util.function.Predicate;

/**
 * Optional integration with Punchy!'s public API.
 *
 * Punchy normally renders first-person hands and held items through its own
 * animation pipeline. The utility belt is a wearable-style 3D model whose
 * vanilla item display transforms already provide the intended hand angle.
 * Ask Punchy to leave only this item to Minecraft, preserving Punchy for all
 * other items and avoiding a hard dependency on Punchy.
 */
public final class PunchyCompat {
    private PunchyCompat() {}

    public static void initialize() {
        if (!FabricLoader.getInstance().isModLoaded("punchy")) {
            return;
        }

        try {
            Class<?> api = Class.forName("punchy.api.PunchyApi");
            Method leaveItemsToMinecraft = api.getMethod(
                    "leaveItemsToMinecraft",
                    String.class,
                    Predicate.class
            );

            Predicate<Object> isUtilityBelt = stack ->
                    stack instanceof ItemStack itemStack
                            && itemStack.getItem() instanceof UtilityBeltItem;

            leaveItemsToMinecraft.invoke(null, UniversalUtilityBelt.MOD_ID, isUtilityBelt);
            UniversalUtilityBelt.LOGGER.info(
                    "Punchy detected: utility belt first-person rendering will use Minecraft's vanilla item transforms."
            );
        } catch (ReflectiveOperationException | LinkageError exception) {
            UniversalUtilityBelt.LOGGER.warn(
                    "Punchy was detected, but its item-render compatibility API could not be registered. "
                            + "The utility belt will use the normal rendering path.",
                    exception
            );
        }
    }
}
