# Belt fixes to apply

Instructions for an AI assistant: apply the diff below to the source files in this repository. It was checked against commit `2fa7e96`. Apply it exactly, without rewriting other code. It has not been compiled or tested.

## What it changes

- **Returning borrowed tools:** tools go back before death, disconnect and server shutdown. Only the borrowed item (or its changed form, such as a filled bucket or map) is taken from the hotbar slot.
- **Missing or full belt:** the item goes to the player's inventory, or drops if there is no room.
- **Duplication:** a tool can no longer be swapped into the slot holding the belt.
- **Settings screen:** rows shrink on short screens so Done stays visible.
- **Allowed items:** adds copper tools and fish, axolotl and tadpole buckets.
- **Build workflow:** sets Gradle 9.9.

## Diff

```diff
diff --git a/.github/workflows/build.yml b/.github/workflows/build.yml
index 312dabf..fe0e472 100644
--- a/.github/workflows/build.yml
+++ b/.github/workflows/build.yml
@@ -20,6 +20,8 @@ jobs:
 
       - name: Set up Gradle dependency cache
         uses: gradle/actions/setup-gradle@v4
+        with:
+          gradle-version: '9.9'
 
       - name: Build mod
         run: chmod +x gradlew && ./gradlew --no-daemon clean build --stacktrace
diff --git a/src/main/java/com/universalutilitybelt/UniversalUtilityBelt.java b/src/main/java/com/universalutilitybelt/UniversalUtilityBelt.java
index 85e679b..51c647f 100644
--- a/src/main/java/com/universalutilitybelt/UniversalUtilityBelt.java
+++ b/src/main/java/com/universalutilitybelt/UniversalUtilityBelt.java
@@ -15,6 +15,8 @@ import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
 import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
 import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
 import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
+import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
+import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
 import java.util.HashMap;
 import java.util.Map;
 import java.util.UUID;
@@ -61,7 +63,7 @@ public class UniversalUtilityBelt implements ModInitializer {
     );
 
     private record BeltLocation(ItemStack stack, Runnable update) {}
-    private record ActiveBeltSelection(ItemStack beltStack, int beltSlot, int hotbarSlot, ItemStack previousStack, boolean automaticToolSelection) {}
+    private record ActiveBeltSelection(ItemStack beltStack, int beltSlot, int hotbarSlot, Item borrowedItem, ItemStack previousStack, boolean automaticToolSelection) {}
     private static final Map<UUID, Map<Integer, ActiveBeltSelection>> ACTIVE_BELT_SELECTIONS = new HashMap<>();
     private static final Map<UUID, Map<Integer, Boolean>> AUTO_RETURN_SETTINGS = new HashMap<>();
 
@@ -199,11 +201,49 @@ public class UniversalUtilityBelt implements ModInitializer {
         player.sendSystemMessage(net.minecraft.network.chat.Component.literal("No available belt slot for that item."), true);
     }
 
-    private static void syncActiveItemToBelt(ActiveBeltSelection active, ServerPlayer player) {
-        ItemStack activeStack = player.getInventory().getItem(active.hotbarSlot()).copy();
-        if (activeStack.isEmpty()) return;
+    /** True if this exact belt stack is still equipped or in the player's inventory. */
+    private static boolean isStillCarried(ServerPlayer player, ItemStack belt) {
+        if (belt.isEmpty()) return false;
+        BeltLocation equippedOrFirst = findBelt(player);
+        if (equippedOrFirst != null && equippedOrFirst.stack() == belt) return true;
+        var inventory = player.getInventory();
+        for (int i = 0; i < inventory.getContainerSize(); i++) {
+            if (inventory.getItem(i) == belt) return true;
+        }
+        return false;
+    }
+
+    /** Whether the stack in the working slot is still the tool that was borrowed. */
+    private static boolean isBorrowedItem(ActiveBeltSelection active, ItemStack stack) {
+        if (stack.isEmpty()) return false;
+        if (stack.is(active.borrowedItem())) return true;
+        // Using a bucket or a blank map turns it into a different item.
+        if (active.borrowedItem() == Items.MAP) return stack.is(Items.FILLED_MAP);
+        return isBucketStack(new ItemStack(active.borrowedItem())) && isBucketStack(stack);
+    }
+
+    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
+        if (stack.isEmpty()) return;
+        player.getInventory().add(stack);
+        if (!stack.isEmpty()) {
+            player.level().addFreshEntity(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack.copy()));
+        }
+    }
 
-        BeltInventory beltInventory = new BeltInventory(active.beltStack());
+    private static void syncActiveItemToBelt(ActiveBeltSelection active, ServerPlayer player, ItemStack activeStack) {
+        BeltLocation location = isStillCarried(player, active.beltStack())
+                ? new BeltLocation(active.beltStack(), player.getInventory()::setChanged)
+                : findBelt(player);
+        // No belt, or an item the belt does not accept: the player keeps it.
+        if (location == null || location.stack().isEmpty()) {
+            giveOrDrop(player, activeStack);
+            return;
+        }
+        BeltInventory beltInventory = new BeltInventory(location.stack(), location.update());
+        if (!beltInventory.canPlaceItem(active.beltSlot(), activeStack)) {
+            giveOrDrop(player, activeStack);
+            return;
+        }
 
         // Buckets should consolidate into an existing compatible radial stack
         // before considering the slot they were withdrawn from. This ensures
@@ -262,17 +302,29 @@ public class UniversalUtilityBelt implements ModInitializer {
                 activeStack.shrink(moved);
             }
         }
-        // If the radial graph has no compatible/empty slot, preserve the remainder in inventory.
-        if (!activeStack.isEmpty()) {
-            player.getInventory().add(activeStack);
-            if (!activeStack.isEmpty()) player.level().addFreshEntity(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), activeStack));
-        }
+        // If the belt has no compatible/empty slot, keep the remainder.
+        giveOrDrop(player, activeStack);
     }
 
     private static void deactivateBeltItem(ServerPlayer player, ActiveBeltSelection active) {
-        syncActiveItemToBelt(active, player);
-        player.getInventory().setItem(active.hotbarSlot(), active.previousStack().copy());
-        player.getInventory().setChanged();
+        var inventory = player.getInventory();
+        ItemStack current = inventory.getItem(active.hotbarSlot());
+        ItemStack borrowed = ItemStack.EMPTY;
+        // Empty the working slot first so leftovers are never overwritten.
+        // Anything other than the borrowed tool stays where it is.
+        if (isBorrowedItem(active, current)) {
+            borrowed = current.copy();
+            inventory.setItem(active.hotbarSlot(), ItemStack.EMPTY);
+        }
+        // Restore the displaced stack before leftovers can claim its slot.
+        ItemStack previous = active.previousStack().copy();
+        if (inventory.getItem(active.hotbarSlot()).isEmpty()) {
+            inventory.setItem(active.hotbarSlot(), previous);
+        } else {
+            giveOrDrop(player, previous);
+        }
+        if (!borrowed.isEmpty()) syncActiveItemToBelt(active, player, borrowed);
+        inventory.setChanged();
         Map<Integer, ActiveBeltSelection> selections = ACTIVE_BELT_SELECTIONS.get(player.getUUID());
         if (selections != null) {
             selections.remove(active.hotbarSlot());
@@ -281,6 +333,17 @@ public class UniversalUtilityBelt implements ModInitializer {
         player.containerMenu.broadcastChanges();
     }
 
+    /** Return every borrowed tool, e.g. before death, disconnect or shutdown. */
+    private static void returnAllBorrowed(ServerPlayer player) {
+        Map<Integer, ActiveBeltSelection> active = ACTIVE_BELT_SELECTIONS.get(player.getUUID());
+        if (active == null) return;
+        // An open belt screen holds an older copy that would overwrite the return.
+        if (player.containerMenu instanceof BeltContainer) player.closeContainer();
+        for (ActiveBeltSelection selection : new java.util.ArrayList<>(active.values())) {
+            deactivateBeltItem(player, selection);
+        }
+    }
+
     private static void toggleActiveBeltItem(ServerPlayer player, int slot, boolean takeWholeStack, boolean automaticToolSelection) {
         if (slot < 0 || slot >= UtilityBeltItem.SLOT_COUNT) return;
         Map<Integer, ActiveBeltSelection> active = activeSelections(player);
@@ -329,6 +392,11 @@ public class UniversalUtilityBelt implements ModInitializer {
         if (utility.isEmpty() || !beltInventory.canPlaceItem(slot, utility)) return;
 
         ItemStack held = player.getInventory().getItem(targetSlot);
+        // Displacing the belt itself would save an old copy of it and duplicate the tool.
+        if (held == location.stack()) {
+            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Select a different slot than the belt."), true);
+            return;
+        }
         ItemStack previous = held.copy();
         if (!returnThisItem && !held.isEmpty() && moveWholeStackToMainInventory(player, held)) previous = ItemStack.EMPTY;
 
@@ -344,7 +412,7 @@ public class UniversalUtilityBelt implements ModInitializer {
         player.getInventory().setSelectedSlot(targetSlot);
         ServerPlayNetworking.send(player, new com.universalutilitybelt.network.SelectHotbarSlotPayload(targetSlot));
         player.getInventory().setChanged();
-        active.put(targetSlot, new ActiveBeltSelection(location.stack(), slot, targetSlot, previous, automaticToolSelection));
+        active.put(targetSlot, new ActiveBeltSelection(location.stack(), slot, targetSlot, heldUtility.getItem(), previous, automaticToolSelection));
         player.containerMenu.broadcastChanges();
     }
 
@@ -421,10 +489,15 @@ public class UniversalUtilityBelt implements ModInitializer {
         ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                 server.execute(() -> {
                     ServerPlayer player = handler.player;
-                    Map<Integer, ActiveBeltSelection> active = ACTIVE_BELT_SELECTIONS.get(player.getUUID());
-                    if (active != null) for (ActiveBeltSelection selection : new java.util.ArrayList<>(active.values())) deactivateBeltItem(player, selection);
+                    returnAllBorrowed(player);
                     AUTO_RETURN_SETTINGS.remove(player.getUUID());
                 }));
+        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
+            if (entity instanceof ServerPlayer player) returnAllBorrowed(player);
+            return true;
+        });
+        ServerLifecycleEvents.SERVER_STOPPING.register(server ->
+                server.getPlayerList().getPlayers().forEach(UniversalUtilityBelt::returnAllBorrowed));
         LOGGER.info("Universal Utility Belt initialized.");
     }
 }
diff --git a/src/main/java/com/universalutilitybelt/client/screen/BeltSettingsScreen.java b/src/main/java/com/universalutilitybelt/client/screen/BeltSettingsScreen.java
index ae99500..1f6d678 100644
--- a/src/main/java/com/universalutilitybelt/client/screen/BeltSettingsScreen.java
+++ b/src/main/java/com/universalutilitybelt/client/screen/BeltSettingsScreen.java
@@ -31,6 +31,8 @@ public class BeltSettingsScreen extends Screen {
     protected void init() {
         int center = width / 2;
         int startY = Math.max(34, height / 2 - 112);
+        // Tighten the rows on short screens so the Done button stays visible.
+        int rowStep = Math.min(22, (height - startY - 24) / 9);
         for (int i = 0; i < 9; i++) {
             final int slot = i;
             ItemStack stack = beltInventory == null ? ItemStack.EMPTY : beltInventory.getItem(i).copy();
@@ -40,12 +42,12 @@ public class BeltSettingsScreen extends Screen {
                 if (Minecraft.getInstance().player != null)
                     ClientPlayNetworking.send(new SetAutoReturnPayload(slot, enabled));
                 b.setMessage(slotLabel(slot, stack));
-            }).bounds(center - 145, startY + i * 22, 290, 20).build());
+            }).bounds(center - 145, startY + i * rowStep, 290, rowStep - 1).build());
             button.active = !stack.isEmpty();
         }
         addRenderableWidget(Button.builder(Component.translatable("gui.done"),
                 b -> Minecraft.getInstance().gui.setScreen(parent))
-                .bounds(center - 100, startY + 202, 200, 20).build());
+                .bounds(center - 100, startY + 9 * rowStep + 2, 200, 20).build());
     }
 
     @Override
diff --git a/src/main/resources/data/universalutilitybelt/tags/item/allowed.json b/src/main/resources/data/universalutilitybelt/tags/item/allowed.json
index 426b879..483585d 100644
--- a/src/main/resources/data/universalutilitybelt/tags/item/allowed.json
+++ b/src/main/resources/data/universalutilitybelt/tags/item/allowed.json
@@ -25,6 +25,10 @@
     "minecraft:golden_hoe",
     "minecraft:diamond_hoe",
     "minecraft:netherite_hoe",
+    "minecraft:copper_pickaxe",
+    "minecraft:copper_axe",
+    "minecraft:copper_shovel",
+    "minecraft:copper_hoe",
     "minecraft:shears",
     "minecraft:spyglass",
     "minecraft:fishing_rod",
@@ -35,6 +39,12 @@
     "minecraft:lava_bucket",
     "minecraft:powder_snow_bucket",
     "minecraft:milk_bucket",
+    "minecraft:cod_bucket",
+    "minecraft:salmon_bucket",
+    "minecraft:pufferfish_bucket",
+    "minecraft:tropical_fish_bucket",
+    "minecraft:axolotl_bucket",
+    "minecraft:tadpole_bucket",
     "minecraft:lead",
     "minecraft:compass",
     "minecraft:recovery_compass",
```
