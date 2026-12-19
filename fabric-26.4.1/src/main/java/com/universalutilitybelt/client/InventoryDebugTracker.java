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

    private static final Map<String, Snapshot> PREVIOUS = new LinkedHashMap<>();
    private static List<SlotView> CURRENT = List.of();
    private static boolean initialized;

    private InventoryDebugTracker() {}

    /** Called each client tick, including while the player changes screens. */
    public static synchronized void tick(Minecraft client) {
        Player player = client.player;
        if (player == null) {
            PREVIOUS.clear();
            CURRENT = List.of();
            initialized = false;
            return;
        }

        LinkedHashMap<String, Snapshot> next = new LinkedHashMap<>();
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            String label = inventorySlotName(i);
            putStack(next, label, inventory.getItem(i));
        }

        ItemStack cursor = player.containerMenu == null
                ? ItemStack.EMPTY : player.containerMenu.getCarried();
        putStack(next, "Cursor", cursor);

        ItemStack equipped = AccessoryCompat.getEquippedBelt(player);
        if (!equipped.isEmpty() && equipped.getItem() instanceof UtilityBeltItem) {
            addBeltContents(next, "Equipped belt", equipped);
        }

        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() instanceof UtilityBeltItem)
                addBeltContents(next, "Belt at " + inventorySlotName(i), stack);
        }
        if (cursor.getItem() instanceof UtilityBeltItem)
            addBeltContents(next, "Belt on cursor", cursor);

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
        }

        PREVIOUS.clear();
        PREVIOUS.putAll(next);
        List<SlotView> view = new ArrayList<>(next.size());
        next.forEach((slot, snapshot) ->
                view.add(new SlotView(slot, snapshot.contents(), snapshot.contents().equals("empty"))));
        CURRENT = List.copyOf(view);
        initialized = true;
    }

    public static synchronized List<SlotView> snapshot() {
        return CURRENT;
    }

    private static void addBeltContents(Map<String, Snapshot> values, String location, ItemStack stack) {
        BeltInventory belt = new BeltInventory(stack);
        for (int slot = 0; slot < UtilityBeltItem.SLOT_COUNT; slot++) {
            String label = location + " pouch " + (slot + 1);
            if (slot >= belt.getContainerSize()) {
                values.put(label, new Snapshot("locked", "locked"));
            } else {
                putStack(values, label, belt.getItem(slot));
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
        String contents = describe(stack);
        values.put(label, new Snapshot(fingerprint, contents));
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
