package com.universalutilitybelt.client;

import com.universalutilitybelt.client.NeoForgeBeltDebugLog.Level;
import com.universalutilitybelt.compat.AccessoryCompat;
import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeContent;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tracks client-visible player and belt contents, logging each observed change. */
public final class NeoForgeInventoryDebugTracker {
    public record SlotView(String slot, String contents, boolean empty) {}
    private record Snapshot(String fingerprint, String contents) {}
    private record Total(String name, int count) {}

    private static final Map<String, Snapshot> PREVIOUS = new LinkedHashMap<>();
    private static final Map<Integer, Snapshot> PREVIOUS_MENU_SLOTS = new LinkedHashMap<>();
    private static final Map<String, String> PREVIOUS_BORROWED_LOCATIONS = new LinkedHashMap<>();
    private static int previousMenuId = -1;
    private static String previousMenuClass = "";
    private static String previousScreenClass = "";
    private static boolean previousMenuWasContainer;
    private static boolean containerInitialized;
    private static final Map<String, Total> PREVIOUS_TOTALS = new LinkedHashMap<>();
    private static List<SlotView> CURRENT = List.of();
    private static boolean initialized;

    private NeoForgeInventoryDebugTracker() {}

    /** Called each client tick, including while the player changes screens. */
    public static synchronized void tick(Minecraft client) {
        Player player = client.player;
        if (player == null) {
            PREVIOUS.clear();
            PREVIOUS_TOTALS.clear();
            PREVIOUS_MENU_SLOTS.clear();
            PREVIOUS_BORROWED_LOCATIONS.clear();
            previousMenuId = -1;
            previousMenuClass = "";
            previousScreenClass = "";
            previousMenuWasContainer = false;
            containerInitialized = false;
            CURRENT = List.of();
            initialized = false;
            return;
        }

        trackContainerAndBorrowedItems(client, player);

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
        if (!equipped.isEmpty() && equipped.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) {
            addToTotals(totals, equipped);
            addBeltContents(next, totals, "Equipped belt", equipped);
        }

        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem && stack != equipped) {
                addBeltContents(next, totals, "Unequipped belt at " + inventorySlotName(i), stack);
            }
        }
        if (cursor.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem && cursor != equipped) {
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
                    NeoForgeBeltDebugLog.add(Level.INFO, "Inventory", message);
                }
            }
            for (Map.Entry<String, Snapshot> entry : PREVIOUS.entrySet()) {
                if (!next.containsKey(entry.getKey())) {
                    NeoForgeBeltDebugLog.add(Level.INFO, "Inventory",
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

    /**
     * Client-only container diagnostics. These events go to the in-game custom
     * BeltDebugLog; this tracker never writes to Minecraft's server/logger output.
     */
    private static void trackContainerAndBorrowedItems(Minecraft client, Player player) {
        AbstractContainerMenu menu = player.containerMenu;
        String menuClass = menu.getClass().getName();
        String screenClass = client.gui.screen() == null
                ? "game" : client.gui.screen().getClass().getName();
        boolean containerMenu = menu != player.inventoryMenu;
        boolean menuChanged = !containerInitialized
                || menu.containerId != previousMenuId
                || !menuClass.equals(previousMenuClass);

        if (menuChanged) {
            if (containerInitialized && previousMenuWasContainer) {
                NeoForgeBeltDebugLog.add(Level.INFO, "ContainerTrace",
                        "MENU_CLOSE menu=" + previousMenuClass + " id=" + previousMenuId
                                + " screen=" + previousScreenClass);
            }
            if (containerMenu) {
                NeoForgeBeltDebugLog.add(Level.INFO, "ContainerTrace",
                        "MENU_OPEN menu=" + menuClass + " id=" + menu.containerId
                                + " screen=" + screenClass + " slots=" + menu.slots.size()
                                + " cursor=" + describe(menu.getCarried()));
            }
            PREVIOUS_MENU_SLOTS.clear();
            for (int i = 0; i < menu.slots.size(); i++) {
                ItemStack stack = menu.slots.get(i).getItem();
                Snapshot snapshot = containerSnapshot(stack);
                PREVIOUS_MENU_SLOTS.put(i, snapshot);
                if (!stack.isEmpty() && containerMenu) {
                    var slot = menu.slots.get(i);
                    NeoForgeBeltDebugLog.add(Level.INFO, "SlotTrace",
                            "SLOT_SNAPSHOT menu=" + menuClass + " id=" + menu.containerId
                                    + " slot=" + i + " slotClass=" + slot.getClass().getName()
                                    + " xy=" + slot.x + "," + slot.y
                                    + " item=" + snapshot.contents());
                }
            }
        } else {
            if (PREVIOUS_MENU_SLOTS.size() != menu.slots.size()) {
                NeoForgeBeltDebugLog.add(Level.WARNING, "ContainerTrace",
                        "MENU_SLOT_COUNT_CHANGED menu=" + menuClass + " id=" + menu.containerId
                                + " before=" + PREVIOUS_MENU_SLOTS.size()
                                + " after=" + menu.slots.size());
            }
            for (int i = 0; i < menu.slots.size(); i++) {
                ItemStack stack = menu.slots.get(i).getItem();
                Snapshot after = containerSnapshot(stack);
                Snapshot before = PREVIOUS_MENU_SLOTS.get(i);
                if (before == null || !before.fingerprint().equals(after.fingerprint())) {
                    var slot = menu.slots.get(i);
                    NeoForgeBeltDebugLog.add(Level.INFO, "SlotTrace",
                            "SLOT_CHANGE menu=" + menuClass + " id=" + menu.containerId
                                    + " slot=" + i + " slotClass=" + slot.getClass().getName()
                                    + " before=" + (before == null ? "unknown" : before.contents())
                                    + " after=" + after.contents()
                                    + " cursor=" + describe(menu.getCarried()));
                }
                PREVIOUS_MENU_SLOTS.put(i, after);
            }
        }

        previousMenuId = menu.containerId;
        previousMenuClass = menuClass;
        previousScreenClass = screenClass;
        previousMenuWasContainer = containerMenu;
        containerInitialized = true;
        trackBorrowedLocations(player, menu);
    }

    private static Snapshot containerSnapshot(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return new Snapshot("empty", "empty");
        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        String fingerprint = itemId + "|" + stack.getCount() + "|" + stack.getComponents().hashCode();
        return new Snapshot(fingerprint, describe(stack));
    }

    private static void trackBorrowedLocations(Player player, AbstractContainerMenu menu) {
        Map<String, List<String>> locations = new LinkedHashMap<>();
        for (int i = 0; i < menu.slots.size(); i++) {
            addBorrowedLocation(locations, menu.slots.get(i).getItem(),
                    "menu:" + menu.getClass().getSimpleName() + "#" + menu.containerId + "/slot:" + i);
        }
        addBorrowedLocation(locations, menu.getCarried(), "cursor");

        ItemStack equipped = AccessoryCompat.getEquippedBelt(player);
        if (!equipped.isEmpty() && equipped.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) {
            addBorrowedBeltContents(locations, equipped, "equipped-belt");
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem && stack != equipped) {
                addBorrowedBeltContents(locations, stack, "player-belt-slot:" + i);
            }
        }

        Map<String, String> current = new LinkedHashMap<>();
        locations.forEach((id, found) -> current.put(id, String.join(";", found)));
        for (Map.Entry<String, String> entry : current.entrySet()) {
            String before = PREVIOUS_BORROWED_LOCATIONS.get(entry.getKey());
            if (before == null) {
                NeoForgeBeltDebugLog.add(Level.INFO, "BorrowTrace",
                        "TRACKING_VISIBLE trackingId=" + entry.getKey()
                                + " location=" + entry.getValue());
            } else if (!before.equals(entry.getValue())) {
                NeoForgeBeltDebugLog.add(Level.INFO, "BorrowTrace",
                        "LOCATION_CHANGE trackingId=" + entry.getKey()
                                + " before=" + before + " after=" + entry.getValue());
            }
        }
        for (Map.Entry<String, String> entry : PREVIOUS_BORROWED_LOCATIONS.entrySet()) {
            if (!current.containsKey(entry.getKey())) {
                NeoForgeBeltDebugLog.add(Level.INFO, "ReturnTrace",
                        "TRACKING_NOT_VISIBLE trackingId=" + entry.getKey()
                                + " lastSeen=" + entry.getValue()
                                + " scope=current client menu, cursor, and visible belt pouches; "
                                + "item may now be in a closed container or another non-player location");
            }
        }
        PREVIOUS_BORROWED_LOCATIONS.clear();
        PREVIOUS_BORROWED_LOCATIONS.putAll(current);
    }

    private static void addBorrowedBeltContents(Map<String, List<String>> locations,
                                                 ItemStack beltStack, String beltLocation) {
        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(beltStack);
        for (int i = 0; i < belt.getContainerSize(); i++) {
            addBorrowedLocation(locations, belt.getItem(i), beltLocation + "/pouch:" + i);
        }
    }

    private static void addBorrowedLocation(Map<String, List<String>> locations,
                                            ItemStack stack, String location) {
        if (stack == null || stack.isEmpty()) return;
        var customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return;
        String trackingId = customData.copyTag()
                .getString("universalutilitybelt_borrowed_id").orElse("");
        if (trackingId.isEmpty()) return;
        locations.computeIfAbsent(trackingId, ignored -> new ArrayList<>())
                .add(location + "[" + describe(stack) + "]");
    }

    public static synchronized List<SlotView> snapshot() {
        return CURRENT;
    }

    private static void addBeltContents(Map<String, Snapshot> values, Map<String, Total> totals,
                                        String location, ItemStack stack) {
        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(stack);
        for (int slot = 0; slot < NeoForgeBeltInventory.SIZE; slot++) {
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
                NeoForgeBeltDebugLog.add(Level.INFO, "Inventory",
                        "TOTAL " + after.name() + ": " + oldCount + " -> " + after.count()
                                + " (" + signedDelta + ")");
            }
        }
        for (Map.Entry<String, Total> entry : PREVIOUS_TOTALS.entrySet()) {
            if (!totals.containsKey(entry.getKey())) {
                NeoForgeBeltDebugLog.add(Level.INFO, "Inventory",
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
        if (stack.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) {
            NeoForgeBeltInventory belt = new NeoForgeBeltInventory(stack);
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
