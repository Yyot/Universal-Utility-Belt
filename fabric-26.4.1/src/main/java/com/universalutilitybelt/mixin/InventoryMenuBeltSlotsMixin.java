package com.universalutilitybelt.mixin;

import com.universalutilitybelt.compat.AccessoryCompat;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.item.UtilityBeltItem;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a stable nine-slot belt column to the vanilla inventory menu.
 *
 * The slots resolve the currently equipped belt on every operation instead of
 * capturing the belt present when InventoryMenu is constructed. InventoryMenu
 * is persistent for the player's lifetime, so a constructor-time snapshot would
 * break when a belt is equipped, removed, or upgraded after joining.
 */
@Mixin(InventoryMenu.class)
public abstract class InventoryMenuBeltSlotsMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void universalutilitybelt$addEquippedBeltSlots(
            Inventory playerInventory, boolean active, Player owner, CallbackInfo ci) {
        for (int slotIndex = 0; slotIndex < UtilityBeltItem.SLOT_COUNT; slotIndex++) {
            ((AbstractContainerMenuAddSlotInvoker) this).universalutilitybelt$invokeAddSlot(
                    new EquippedBeltSlot(owner, slotIndex, -18, 18 + slotIndex * 18));
        }
    }

    /** A menu slot whose backing belt is looked up live on both logical sides. */
    private static final class EquippedBeltSlot extends Slot {
        private final Player owner;
        private final int beltIndex;
        private ItemStack cachedOwner = ItemStack.EMPTY;
        private BeltInventory cachedInventory;

        private EquippedBeltSlot(Player owner, int beltIndex, int x, int y) {
            super(new SimpleContainer(UtilityBeltItem.SLOT_COUNT), beltIndex,
                    x, y, Slot.Section.INVENTORY);
            this.owner = owner;
            this.beltIndex = beltIndex;
        }

        private BeltInventory currentInventory() {
            ItemStack equipped = AccessoryCompat.getEquippedBelt(owner);
            if (equipped != cachedOwner) {
                cachedOwner = equipped;
                cachedInventory = !equipped.isEmpty() && equipped.getItem() instanceof UtilityBeltItem
                        ? UtilityBeltItem.getInventory(equipped) : null;
            }
            if (cachedInventory == null || beltIndex >= cachedInventory.getContainerSize()) return null;

            // The inventory menu is persistent. Other server-side paths can update
            // the same belt stack while this menu remains open, so refresh this
            // cached view before every slot operation to prevent stale snapshots
            // from overwriting newer belt contents.
            cachedInventory.refreshFromOwner();
            return cachedInventory;
        }

        @Override
        public boolean isActive() {
            return currentInventory() != null;
        }

        @Override
        public ItemStack getItem() {
            BeltInventory inventory = currentInventory();
            return inventory == null ? ItemStack.EMPTY : inventory.getItem(beltIndex);
        }

        @Override
        public void set(ItemStack stack) {
            BeltInventory inventory = currentInventory();
            if (inventory == null) return;
            inventory.setItem(beltIndex, stack);
        }

        @Override
        public ItemStack remove(int amount) {
            BeltInventory inventory = currentInventory();
            if (inventory == null || amount <= 0) return ItemStack.EMPTY;
            return inventory.removeItem(beltIndex, amount);
        }

        @Override
        public void setByPlayer(ItemStack stack) {
            set(stack);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            BeltInventory inventory = currentInventory();
            return inventory != null && inventory.canPlaceItem(beltIndex, stack);
        }

        @Override
        public boolean mayPickup(Player player) {
            return currentInventory() != null && !getItem().isEmpty();
        }

        @Override
        public int getMaxStackSize() {
            BeltInventory inventory = currentInventory();
            return inventory == null ? 0 : inventory.getMaxStackSize();
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            BeltInventory inventory = currentInventory();
            return inventory == null ? 0 : Math.min(inventory.getMaxStackSize(), stack.getMaxStackSize());
        }

        @Override
        public void setChanged() {
            BeltInventory inventory = currentInventory();
            if (inventory != null) inventory.setChanged();
        }
    }
}
