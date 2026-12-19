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
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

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

    /**
     * Vanilla's InventoryMenu quick-move ranges predate the appended belt slots.
     * Give belt slots the standard shift-click route back into the player's
     * main inventory/hotbar instead of silently returning an empty stack.
     */
    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true, remap = false)
    private void universalutilitybelt$quickMoveFromBelt(Player player, int slotIndex,
            CallbackInfoReturnable<ItemStack> cir) {
        var slots = ((AbstractContainerMenuAddSlotInvoker) this).universalutilitybelt$getSlots();
        if (slotIndex < 0 || slotIndex >= slots.size()
                || !(slots.get(slotIndex) instanceof BeltPouchMenuSlot)) return;

        Slot sourceSlot = slots.get(slotIndex);
        if (!sourceSlot.isActive() || !sourceSlot.hasItem() || !sourceSlot.mayPickup(player)) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }

        ItemStack source = sourceSlot.getItem();
        ItemStack original = source.copy();
        int originalCount = source.getCount();
        if (!((AbstractContainerMenuAddSlotInvoker) this).universalutilitybelt$invokeMoveItemStackTo(source, 9, 46, false)
                || source.getCount() == originalCount) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }

        if (source.isEmpty()) sourceSlot.setByPlayer(ItemStack.EMPTY);
        else sourceSlot.setChanged();
        sourceSlot.onTake(player, source);
        cir.setReturnValue(original);
    }
    @Inject(method = "<init>", at = @At("TAIL"))
    private void universalutilitybelt$addEquippedBeltSlots(
            Inventory playerInventory, boolean active, Player owner, CallbackInfo ci) {
        // A dedicated, always-visible equipment slot above the offhand slot.
        // It is a view of Trinkets' legs/belt slot, not a second storage location.
        ((AbstractContainerMenuAddSlotInvoker) this).universalutilitybelt$invokeAddSlot(
                new WornBeltEquipmentSlot(owner, 77, 44));
        for (int slotIndex = 0; slotIndex < UtilityBeltItem.SLOT_COUNT; slotIndex++) {
            ((AbstractContainerMenuAddSlotInvoker) this).universalutilitybelt$invokeAddSlot(
                    new EquippedBeltSlot(owner, slotIndex, -18, 18 + slotIndex * 18));
        }
    }

    /** Dedicated vanilla-inventory view of the optional worn accessory slot. */
    private static final class WornBeltEquipmentSlot extends Slot {
        private final Player owner;

        private WornBeltEquipmentSlot(Player owner, int x, int y) {
            super(new SimpleContainer(1), 0, x, y, Slot.Section.INVENTORY);
            this.owner = owner;
        }

        @Override
        public boolean isActive() {
            return AccessoryCompat.hasBeltSlot(owner);
        }

        @Override
        public ItemStack getItem() {
            return AccessoryCompat.getEquippedBelt(owner);
        }

        @Override
        public void set(ItemStack stack) {
            AccessoryCompat.setEquippedBelt(owner, stack);
        }

        @Override
        public ItemStack remove(int amount) {
            ItemStack worn = getItem();
            if (amount <= 0 || worn.isEmpty()) return ItemStack.EMPTY;
            ItemStack removed = worn.copy();
            AccessoryCompat.setEquippedBelt(owner, ItemStack.EMPTY);
            return removed;
        }

        @Override
        public void setByPlayer(ItemStack stack) {
            set(stack);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (!isActive() || stack.isEmpty() || !(stack.getItem() instanceof UtilityBeltItem)
                    || stack.getCount() != 1) return false;
            ItemStack worn = getItem();
            return worn.isEmpty() || ItemStack.isSameItemSameComponents(worn, stack);
        }

        @Override
        public boolean mayPickup(Player player) {
            return isActive() && !getItem().isEmpty();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return 1;
        }

        @Override
        public void setChanged() {
            // AccessoryCompat writes directly to the backing accessory inventory.
        }
    }

    /** A menu slot whose backing belt is looked up live on both logical sides. */
    private static final class EquippedBeltSlot extends Slot implements BeltPouchMenuSlot {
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

        @Override
        public int universalutilitybelt$getBeltIndex() {
            return beltIndex;
        }

        private BeltInventory currentInventory() {
            ItemStack equipped = AccessoryCompat.getEquippedBelt(owner);
            if (equipped != cachedOwner) {
                cachedOwner = equipped;
                cachedInventory = !equipped.isEmpty() && equipped.getItem() instanceof UtilityBeltItem
                        ? UtilityBeltItem.getInventory(equipped) : null;
            }
            // The persistent inventory menu can outlive changes made through other belt views.
            // Refresh the cached component snapshot before exposing this slot.
            if (cachedInventory != null) cachedInventory.refreshFromOwner();
            if (cachedInventory == null || beltIndex >= cachedInventory.getContainerSize()) return null;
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
