package com.universalutilitybelt.client;

import com.universalutilitybelt.client.BeltDebugLog.Level;
import com.universalutilitybelt.compat.AccessoryCompat;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tracks client-visible player and belt contents, logging each observed change. */
public final class InventoryDebugTracker {
    public record SlotView(String slot, String contents, boolean empty) {}
    private record Snapshot(String fingerprint, String contents) {}
    private record Total(String name, int count) {}

    private static final Map<String, Snapshot> PREVIOUS = new LinkedHashMap<>();
    private static final Map<String, Total> PREVIOUS_TOTALS = new LinkedHashMap<>();
    private static List<SlotView> CURRENT = List.of();
    private static boolean initialized;

    private InventoryDebugTracker() {}

    /** Called each client tick, including while the player changes screens. */
    public static synchronized void tick(Minecraft client) {
        Player player = client.player;
        if (player == null) {
            PREVIOUS.clear();
            PREVIOUS_TOTALS.clear();
            CURRENT = List.of();
            initialized = false;
            return;
        }

        LinkedHashMap<String, Snapshot> next = new LinkedHashMap<>();
        LinkedHashMap<String, Total> totals = new LinkedHashMap<>();
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            String label = inventorySlotName(i);
            ItemStack stack = inventory.getItem(i);
            putStack(next, label, stack);
            addToTotals(totals, stack);
        }

        ItemStack cursor = player.containerMenu == null
                ? ItemStack.EMPTY : player.containerMenu.getCarried();
        putStack(next, "Cursor", cursor);
        addToTotals(totals, cursor);

        ItemStack equipped = AccessoryCompat.getEquippedBelt(player);
        if (!equipped.isEmpty() && equipped.getItem() instanceof UtilityBeltItem) {
            addToTotals(totals, equipped);
            addBeltContents(next, totals, "Equipped belt", equipped);
        }

        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() instanceof UtilityBeltItem && stack != equipped) {
                addBeltContents(next, totals, "Unequipped belt at " + inventorySlotName(i), stack);
            }
        }
        if (cursor.getItem() instanceof UtilityBeltItem && cursor != equipped) {
            addBeltContents(next, totals, "Unequipped belt on cursor", cursor);
        }

        if (initialized) {
            for (Map.Entry<String, Snapshot> entry : next.entrySet()) {
                Snapshot before = PREVIOUS.get(entry.getKey());
                Snapshot after = entry.getValue();
                if (before == null || !before.fingerprint().equals(after.fingerprint())) {
                    String oldContents = before == null ? "empty" : before.contents();
                    String message = oldContents.equals(after.contents())
                            ? entry.getKey() + " data changed: " + after.contents()
                            : entry.getKey() + ": " + oldContents + " -> " + after.contents();
                    BeltDebugLog.add(Level.INFO, "Inventory", message);
                }
            }
            for (Map.Entry<String, Snapshot> entry : PREVIOUS.entrySet()) {
                if (!next.containsKey(entry.getKey())) {
                    BeltDebugLog.add(Level.INFO, "Inventory",
                            entry.getKey() + ": " + entry.getValue().contents() + " -> empty");
                }
            }
            logTotalChanges(totals);
        }

        PREVIOUS.clear();
        PREVIOUS.putAll(next);
        PREVIOUS_TOTALS.clear();
        PREVIOUS_TOTALS.putAll(totals);

        List<SlotView> view = new ArrayList<>(next.size());
        next.forEach((slot, snapshot) -> {
            boolean empty = snapshot.contents().equals("empty") || snapshot.contents().equals("locked");
            view.add(new SlotView(slot, snapshot.contents(), empty));
        });
        CURRENT = List.copyOf(view);
        initialized = true;
    }

    public static synchronized List<SlotView> snapshot() {
        return CURRENT;
    }

    private static void addBeltContents(Map<String, Snapshot> values, Map<String, Total> totals,
                                        String location, ItemStack stack) {
        BeltInventory belt = new BeltInventory(stack);
        for (int slot = 0; slot < UtilityBeltItem.SLOT_COUNT; slot++) {
            String label = location + " pouch " + (slot + 1);
            if (slot >= belt.getContainerSize()) {
                values.put(label, new Snapshot("locked", "locked"));
            } else {
                ItemStack contents = belt.getItem(slot);
                putStack(values, label, contents);
                addToTotals(totals, contents);
            }
        }
    }

    private static void addToTotals(Map<String, Total> totals, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        String name = stack.getHoverName().getString();
        Total previous = totals.get(itemId);
        totals.put(itemId, new Total(name, (previous == null ? 0 : previous.count()) + stack.getCount()));
    }

    private static void logTotalChanges(Map<String, Total> totals) {
        for (Map.Entry<String, Total> entry : totals.entrySet()) {
            Total before = PREVIOUS_TOTALS.get(entry.getKey());
            Total after = entry.getValue();
            int oldCount = before == null ? 0 : before.count();
            if (oldCount != after.count()) {
                int delta = after.count() - oldCount;
                String signedDelta = delta > 0 ? "+" + delta : Integer.toString(delta);
                BeltDebugLog.add(Level.INFO, "Inventory",
                        "TOTAL " + after.name() + ": " + oldCount + " -> " + after.count()
                                + " (" + signedDelta + ")");
            }
        }
        for (Map.Entry<String, Total> entry : PREVIOUS_TOTALS.entrySet()) {
            if (!totals.containsKey(entry.getKey())) {
                BeltDebugLog.add(Level.INFO, "Inventory",
                        "TOTAL " + entry.getValue().name() + ": " + entry.getValue().count()
                                + " -> 0 (-" + entry.getValue().count() + ")");
            }
        }
    }

    private static void putStack(Map<String, Snapshot> values, String label, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            values.put(label, new Snapshot("empty", "empty"));
            return;
        }

        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        String fingerprint = itemId + "|" + stack.getCount() + "|" + stack.getComponents().hashCode();
        values.put(label, new Snapshot(fingerprint, describe(stack)));
    }

    private static String describe(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "empty";
        StringBuilder description = new StringBuilder()
                .append(stack.getHoverName().getString())
                .append(" x")
                .append(stack.getCount());
        if (stack.isDamageableItem()) {
            description.append(" (damage ")
                    .append(stack.getDamageValue())
                    .append('/')
                    .append(stack.getMaxDamage())
                    .append(')');
        }
        if (stack.getItem() instanceof UtilityBeltItem) {
            BeltInventory belt = new BeltInventory(stack);
            int occupied = 0;
            for (int slot = 0; slot < belt.getContainerSize(); slot++) {
                if (!belt.getItem(slot).isEmpty()) occupied++;
            }
            description.append(" [").append(occupied).append(" pouch items]");
        }
        return description.toString();
    }

    private static String inventorySlotName(int slot) {
        if (slot >= 0 && slot < 9) return "Hotbar " + (slot + 1);
        if (slot >= 9 && slot < 36) return "Main " + (slot - 8);
        if (slot >= 36 && slot < 40) return "Armor " + (slot - 35);
        if (slot == 40) return "Offhand";
        return "Player slot " + slot;
    }
}
