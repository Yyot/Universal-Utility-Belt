package com.universalutilitybelt.compat;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Predicate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Runtime-only bridge to Trinkets Updated; the belt itself never depends on it. */
public final class AccessoryCompat {
    private static final String API_CLASS = "eu.pb4.trinkets.api.TrinketsApi";
    private static final String SLOT_ID = "legs/belt";
    private static final Logger LOGGER = LoggerFactory.getLogger("universalutilitybelt");
    private static final Set<String> REPORTED_FAILURES = ConcurrentHashMap.newKeySet();
    private static volatile boolean apiLookupAttempted;
    private static volatile Method getAttachmentMethod;
    private static final ConcurrentMap<MethodKey, Method> METHOD_CACHE = new ConcurrentHashMap<>();

    private record MethodKey(Class<?> owner, String name, List<Class<?>> parameterTypes) {}

    private AccessoryCompat() {}

    public static ItemStack getEquippedBelt(Player player) {
        Object slot = getBeltSlot(player);
        if (slot == null) return ItemStack.EMPTY;
        try {
            if (intValue(invoke(slot, "getContainerSize")) <= 0) return ItemStack.EMPTY;
            Object stack = invoke(slot, "getItem", new Class<?>[]{int.class}, 0);
            return stack instanceof ItemStack itemStack ? itemStack : ItemStack.EMPTY;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            reportFailure("read equipped belt", failure);
            return ItemStack.EMPTY;
        }
    }

    public static boolean isEquipped(Player player, ItemStack expected) {
        return !expected.isEmpty() && getEquippedBelt(player) == expected;
    }

    /** True when the optional Trinkets API exposes the dedicated belt equipment slot. */
    public static boolean hasBeltSlot(Player player) {
        return getBeltSlot(player) != null;
    }

    /** Re-set the exact equipped stack so Trinkets marks mutated belt contents dirty and syncs them. */
    public static boolean syncEquippedBelt(Player player, ItemStack expected, Predicate<ItemStack> isBelt) {
        if (expected == null || expected.isEmpty() || !isBelt.test(expected)) return false;
        Object slot = getBeltSlot(player);
        if (slot == null) return false;
        try {
            if (intValue(invoke(slot, "getContainerSize")) <= 0) return false;
            Object current = invoke(slot, "getItem", new Class<?>[]{int.class}, 0);
            if (!(current instanceof ItemStack currentStack) || currentStack.isEmpty()
                    || !isBelt.test(currentStack) || currentStack != expected) return false;
            invoke(slot, "setItem", new Class<?>[]{int.class, ItemStack.class}, 0, expected);
            Object stored = invoke(slot, "getItem", new Class<?>[]{int.class}, 0);
            return stored instanceof ItemStack actual && ItemStack.isSameItemSameComponents(actual, expected);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            reportFailure("sync equipped belt", failure);
            return false;
        }
    }

    public static boolean tryEquipBelt(ServerPlayer player, InteractionHand hand, Predicate<ItemStack> isBelt) {
        Object slot = getBeltSlot(player);
        if (slot == null) return false;
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty() || !isBelt.test(held)) return false;
        try {
            if (intValue(invoke(slot, "getContainerSize")) <= 0) return false;
            Object existing = invoke(slot, "getItem", new Class<?>[]{int.class}, 0);
            if (!(existing instanceof ItemStack existingStack)) return false;
            // The dedicated belt slot may exchange belts, but must never displace
            // an unrelated accessory or consume a stacked belt during a swap.
            if (!existingStack.isEmpty() && !isBelt.test(existingStack)) return false;
            if (!existingStack.isEmpty() && held.getCount() != 1) return false;
            Object canPlace = invoke(slot, "canPlaceItem", new Class<?>[]{int.class, ItemStack.class}, 0, held);
            if (!(canPlace instanceof Boolean allowed) || !allowed) return false;

            // Preserve the exact previous stack object: borrowed-tool records use
            // belt identity to return a loan to the belt that originally issued it.
            ItemStack previous = existingStack;
            ItemStack replacement = held.copyWithCount(1);
            try {
                invoke(slot, "setItem", new Class<?>[]{int.class, ItemStack.class}, 0, replacement);
                Object updated = invoke(slot, "getItem", new Class<?>[]{int.class}, 0);
                if (!(updated instanceof ItemStack updatedStack)
                        || !ItemStack.isSameItemSameComponents(updatedStack, replacement)) {
                    invoke(slot, "setItem", new Class<?>[]{int.class, ItemStack.class}, 0, previous);
                    return false;
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
                try {
                    invoke(slot, "setItem", new Class<?>[]{int.class, ItemStack.class}, 0, previous);
                } catch (ReflectiveOperationException | RuntimeException | LinkageError rollbackFailure) {
                    reportFailure("rollback belt equip", rollbackFailure);
                }
                return false;
            }

            if (previous.isEmpty()) {
                held.shrink(1);
                player.setItemInHand(hand, held.isEmpty() ? ItemStack.EMPTY : held);
            } else {
                player.setItemInHand(hand, previous);
            }
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            reportFailure("equip belt", failure);
            return false;
        }
    }

    private static Object getBeltSlot(Player player) {
        try {
            Method method = resolveGetAttachment(player);
            if (method == null) return null;
            Object attachment = method.invoke(null, player);
            return attachment == null ? null
                    : invoke(attachment, "getInventory", new Class<?>[]{String.class}, SLOT_ID);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            reportFailure("resolve belt slot", failure);
            return null;
        }
    }

    private static Method resolveGetAttachment(Player player) {
        if (!apiLookupAttempted) {
            synchronized (AccessoryCompat.class) {
                if (!apiLookupAttempted) {
                    try {
                        Class<?> api = Class.forName(API_CLASS, false, AccessoryCompat.class.getClassLoader());
                        for (Method method : api.getMethods()) {
                            if (method.getName().equals("getAttachment") && method.getParameterCount() == 1
                                    && method.getParameterTypes()[0].isAssignableFrom(player.getClass())) {
                                getAttachmentMethod = method;
                                break;
                            }
                        }
                    } catch (ClassNotFoundException ignored) {
                        // Trinkets is an optional dependency; absence is normal.
                        getAttachmentMethod = null;
                    } catch (LinkageError failure) {
                        reportFailure("load Trinkets API", failure);
                        getAttachmentMethod = null;
                    } finally {
                        apiLookupAttempted = true;
                    }
                }
            }
        }
        Method method = getAttachmentMethod;
        return method != null && method.getParameterTypes()[0].isInstance(player) ? method : null;
    }

    private static Object invoke(Object target, String name) throws ReflectiveOperationException {
        return invoke(target, name, new Class<?>[0]);
    }

    private static Object invoke(Object target, String name, Class<?>[] types, Object... args)
            throws ReflectiveOperationException {
        MethodKey key = new MethodKey(target.getClass(), name, List.of(types));
        Method method = METHOD_CACHE.get(key);
        if (method == null) {
            method = target.getClass().getMethod(name, types);
            Method existing = METHOD_CACHE.putIfAbsent(key, method);
            if (existing != null) method = existing;
        }
        if (!method.canAccess(target)) method.setAccessible(true);
        return method.invoke(target, args);
    }

    private static void reportFailure(String operation, Throwable failure) {
        String key = operation + ":" + failure.getClass().getName();
        if (REPORTED_FAILURES.add(key)) {
            LOGGER.warn("Optional Trinkets integration failed during {}: {}", operation, failure.toString());
        }
    }

    private static int intValue(Object value) {
        return value instanceof Number number ? number.intValue() : 0;
    }
}